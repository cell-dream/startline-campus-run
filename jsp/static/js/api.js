/* 同源 AJAX 封装：使用 Session Cookie，不保存/发送 token，不写死 /api 前缀 */
(function () {
  const SL = (window.SL = window.SL || {});

  SL.ctx = function () {
    return (window.STARTLINE && window.STARTLINE.ctx) || '';
  };

  SL.redirectLogin = function () {
    const path = location.pathname + location.search;
    if (path === SL.ctx() + '/login') return;
    location.href = SL.ctx() + '/login?redirect=' + encodeURIComponent(path);
  };

  function buildQuery(params) {
    if (!params) return '';
    const parts = [];
    Object.keys(params).forEach(function (key) {
      const value = params[key];
      if (value === undefined || value === null || value === '') return;
      parts.push(encodeURIComponent(key) + '=' + encodeURIComponent(value));
    });
    return parts.length ? '?' + parts.join('&') : '';
  }

  function handleBizError(body, status) {
    const code = body && body.code;
    const msg = (body && body.msg) || '';
    if (status === 401 || code === 1002) {
      SL.redirectLogin();
      return;
    }
    if (status === 403 || code === 1003) {
      SL.toast(msg || '权限不足', 'error');
      return;
    }
    if (status === 400) {
      SL.toast(msg || '请求参数有误', 'error');
      return;
    }
    if (status === 500 || code === 5000) {
      SL.toast(msg || '系统异常，请稍后重试', 'error');
      return;
    }
    SL.toast(msg || '操作失败', 'error');
  }

  async function apiFetch(path, options) {
    const opts = Object.assign({ credentials: 'same-origin' }, options || {});
    const headers = Object.assign({ Accept: 'application/json' }, opts.headers || {});
    let body = opts.body;
    if (body !== undefined && body !== null && !(body instanceof FormData) && typeof body !== 'string') {
      body = JSON.stringify(body);
      headers['Content-Type'] = 'application/json';
    }
    if (body === undefined) body = null;
    opts.headers = headers;
    opts.body = body;

    let res;
    try {
      res = await fetch(SL.ctx() + path, opts);
    } catch (e) {
      SL.toast('网络异常，请稍后重试', 'error');
      throw e;
    }

    if (opts.responseType === 'blob') {
      const contentType = String(res.headers.get('content-type') || '').toLowerCase();
      if (contentType.indexOf('application/json') >= 0) {
        let json = {};
        try {
          json = await res.json();
        } catch (e) {
          json = {};
        }
        if (json.code === 0) {
          return { data: json.data, headers: res.headers, response: res };
        }
        handleBizError(json, res.status);
        throw new Error(json.msg || '下载失败');
      }
      if (!res.ok) {
        handleBizError(null, res.status);
        throw new Error('下载失败');
      }
      return { data: await res.blob(), headers: res.headers, response: res };
    }

    let json;
    try {
      json = await res.json();
    } catch (e) {
      if (res.status === 401) {
        SL.redirectLogin();
      } else {
        SL.toast('系统异常，请稍后重试', 'error');
      }
      throw e;
    }

    if (res.ok && json && json.code === 0) {
      return json.data;
    }
    handleBizError(json || {}, res.status);
    const err = new Error((json && json.msg) || '操作失败');
    err.code = json && json.code;
    err.status = res.status;
    throw err;
  }

  function get(path, params, extra) {
    const options = Object.assign({ method: 'GET' }, extra || {});
    const query = buildQuery(params);
    return apiFetch(path + query, options);
  }

  function post(path, body, extra) {
    return apiFetch(path, Object.assign({ method: 'POST', body: body === undefined ? {} : body }, extra || {}));
  }

  function put(path, body, extra) {
    return apiFetch(path, Object.assign({ method: 'PUT', body: body === undefined ? {} : body }, extra || {}));
  }

  function blob(path, params) {
    return apiFetch(path + buildQuery(params), { method: 'GET', responseType: 'blob' });
  }

  function saveBlobResponse(response, fallbackName) {
    const data = response && response.data;
    const blobData = data instanceof Blob ? data : new Blob([data || '']);
    let filename = fallbackName || 'download.bin';
    const disposition =
      (response && response.headers && typeof response.headers.get === 'function'
        ? response.headers.get('content-disposition')
        : '') || '';
    const match = /filename\*?=(?:UTF-8''|")?([^";]+)/i.exec(disposition);
    if (match) {
      try {
        filename = decodeURIComponent(match[1].replace(/"/g, ''));
      } catch (e) {
        filename = match[1];
      }
    }
    const url = URL.createObjectURL(blobData);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    document.body.appendChild(link);
    link.click();
    link.remove();
    setTimeout(function () {
      URL.revokeObjectURL(url);
    }, 1000);
  }

  SL.api = { fetch: apiFetch, get: get, post: post, put: put, blob: blob, saveBlob: saveBlobResponse };
  window.apiFetch = apiFetch;
})();
