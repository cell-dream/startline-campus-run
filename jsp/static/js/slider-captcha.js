/* 滑块拼图验证码（原生复刻滑块拼图组件）与密码加密工具 */
(function () {
  const SL = (window.SL = window.SL || {});

  SL.clamp = function (value, min, max) {
    const n = Number(value);
    if (Number.isNaN(n)) return min;
    return Math.min(Math.max(n, min), max);
  };

  SL.calcMaxPieceX = function (bgWidth, pieceSize) {
    return Math.max(0, Math.floor((Number(bgWidth) || 0) - (Number(pieceSize) || 0)));
  };

  SL.calcMaxKnobX = function (trackWidth, knobWidth) {
    return Math.max(0, Math.floor((Number(trackWidth) || 0) - (Number(knobWidth) || 0)));
  };

  SL.calcRatio = function (knobX, maxKnobX) {
    const max = Number(maxKnobX) || 0;
    if (max <= 0) return 0;
    return SL.clamp((Number(knobX) || 0) / max, 0, 1);
  };

  SL.calcCaptchaX = function (knobX, maxKnobX, maxPieceX) {
    const limit = Math.max(0, Math.floor(Number(maxPieceX) || 0));
    return SL.clamp(Math.round(SL.calcRatio(knobX, maxKnobX) * limit), 0, limit);
  };

  SL.normalizeCaptchaImage = function (raw) {
    const text = raw === null || raw === undefined ? '' : String(raw).trim();
    if (!text) return '';
    if (text.indexOf('data:') === 0 || text.indexOf('http') === 0 || text.indexOf('blob:') === 0) return text;
    return 'data:image/png;base64,' + text;
  };

  /* RSA-OAEP(SHA-256) 密码加密（utils/passwordCrypto.js） */
  function base64ToBytes(base64) {
    const binary = atob(base64);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i += 1) bytes[i] = binary.charCodeAt(i);
    return bytes;
  }

  function bytesToBase64(bytes) {
    let binary = '';
    const chunk = 0x8000;
    for (let i = 0; i < bytes.length; i += chunk) {
      binary += String.fromCharCode.apply(null, bytes.subarray(i, i + chunk));
    }
    return btoa(binary);
  }

  SL.encryptPassword = async function (plainPassword, publicKeyBase64) {
    const subtle = globalThis.crypto && globalThis.crypto.subtle;
    if (!subtle) {
      throw new Error('当前环境不支持密码加密，请使用 HTTPS 或 localhost 访问');
    }
    if (!publicKeyBase64) {
      throw new Error('缺少服务端公钥');
    }
    const publicKey = await subtle.importKey(
      'spki',
      base64ToBytes(publicKeyBase64),
      { name: 'RSA-OAEP', hash: 'SHA-256' },
      false,
      ['encrypt']
    );
    const data = new TextEncoder().encode(String(plainPassword === undefined ? '' : plainPassword));
    const encrypted = await subtle.encrypt({ name: 'RSA-OAEP' }, publicKey, data);
    return bytesToBase64(new Uint8Array(encrypted));
  };

  /* 滑块拼图组件 */
  const KNOB_WIDTH = 40;
  const TRACK_INSET = 4;

  SL.SliderCaptcha = function (container, options) {
    const opts = Object.assign({ onConfirm: null, onRefresh: null }, options || {});
    container.innerHTML =
      '<div class="slider-captcha">' +
      '<div class="slider-captcha__stage">' +
      '<img class="slider-captcha__bg" alt="滑块验证码背景" draggable="false" hidden>' +
      '<img class="slider-captcha__piece" alt="拼图块" draggable="false" hidden>' +
      '<div class="slider-captcha__mask" hidden>验证码加载中...</div>' +
      '<button type="button" class="slider-captcha__mask slider-captcha__retry" hidden>验证码加载失败，点击重试</button>' +
      '<button type="button" class="slider-captcha__refresh" title="换一张" hidden>换一张</button>' +
      '</div>' +
      '<div class="slider-captcha__track">' +
      '<div class="slider-captcha__fill"></div>' +
      '<svg class="slider-captcha__icon slider-captcha__icon--left" viewBox="0 0 100 100" preserveAspectRatio="xMidYMid meet" aria-hidden="true"><path d="M30,46V38a20,20,0,0,1,40,0v8a8,8,0,0,1,8,8V74a8,8,0,0,1-8,8H30a8,8,0,0,1-8-8V54A8,8,0,0,1,30,46Zm32-8v8H38V38a12,12,0,0,1,24,0Z" fill-rule="evenodd"></path></svg>' +
      '<svg class="slider-captcha__icon slider-captcha__icon--right" viewBox="0 0 100 100" preserveAspectRatio="xMidYMid meet" aria-hidden="true"><path d="M50,18A19.9,19.9,0,0,0,30,38v8a8,8,0,0,0-8,8V74a8,8,0,0,0,8,8H70a8,8,0,0,0,8-8V54a8,8,0,0,0-8-8H38V38a12,12,0,0,1,23.6-3,4,4,0,1,0,7.8-2A20.1,20.1,0,0,0,50,18Z"></path></svg>' +
      '<span class="slider-captcha__hint">向右拖动滑块完成拼图</span>' +
      '<button type="button" class="slider-captcha__knob" aria-label="拖动滑块完成拼图" disabled></button>' +
      '</div></div>';

    const stage = container.querySelector('.slider-captcha__stage');
    const bgEl = container.querySelector('.slider-captcha__bg');
    const pieceEl = container.querySelector('.slider-captcha__piece');
    const maskEl = container.querySelector('.slider-captcha__mask');
    const retryEl = container.querySelector('.slider-captcha__retry');
    const refreshEl = container.querySelector('.slider-captcha__refresh');
    const trackEl = container.querySelector('.slider-captcha__track');
    const fillEl = container.querySelector('.slider-captcha__fill');
    const hintEl = container.querySelector('.slider-captcha__hint');
    const knobEl = container.querySelector('.slider-captcha__knob');

    const state = {
      captchaKey: '',
      bgSrc: '',
      pieceSrc: '',
      bgWidth: 300,
      bgHeight: 160,
      pieceSize: 46,
      pieceY: 0,
      loading: false,
      loadFailed: false,
      knobX: 0,
      trackWidth: 0,
      dragging: false,
      moved: false,
      activePointerId: null
    };
    let dragStartX = 0;
    let dragStartKnobX = 0;

    function maxPieceX() {
      return SL.calcMaxPieceX(state.bgWidth, state.pieceSize);
    }
    function maxKnobX() {
      return SL.calcMaxKnobX(Math.max(0, state.trackWidth - TRACK_INSET * 2), KNOB_WIDTH);
    }
    function isReady() {
      return !state.loading && Boolean(state.bgSrc && state.pieceSrc) && !state.loadFailed;
    }
    function showError() {
      return !state.loading && (!state.bgSrc || !state.pieceSrc || state.loadFailed);
    }

    function render() {
      stage.style.aspectRatio = state.bgWidth + ' / ' + state.bgHeight;
      if (state.bgSrc && !state.loadFailed) {
        bgEl.hidden = false;
        bgEl.src = state.bgSrc;
      } else {
        bgEl.hidden = true;
      }
      if (state.pieceSrc && !state.loadFailed) {
        const ratio = SL.calcRatio(state.knobX, maxKnobX());
        const pieceX = ratio * maxPieceX();
        pieceEl.hidden = false;
        pieceEl.src = state.pieceSrc;
        pieceEl.style.left = (pieceX / state.bgWidth) * 100 + '%';
        pieceEl.style.top = (state.pieceY / state.bgHeight) * 100 + '%';
        pieceEl.style.width = (state.pieceSize / state.bgWidth) * 100 + '%';
        pieceEl.style.height = (state.pieceSize / state.bgHeight) * 100 + '%';
      } else {
        pieceEl.hidden = true;
      }
      maskEl.hidden = !state.loading;
      retryEl.hidden = !(showError() && !state.loading);
      refreshEl.hidden = state.loading || showError();
      hintEl.hidden = !(isReady() && state.knobX <= 0);
      knobEl.disabled = !isReady();
      knobEl.style.left = TRACK_INSET + state.knobX + 'px';
      trackEl.classList.toggle('is-dragging', state.dragging);
      if (state.knobX <= 0) {
        fillEl.style.width = '0px';
      } else if (maxKnobX() > 0 && state.knobX >= maxKnobX()) {
        fillEl.style.width = '100%';
      } else {
        fillEl.style.width = Math.min(state.trackWidth || Number.MAX_SAFE_INTEGER, TRACK_INSET + state.knobX + KNOB_WIDTH) + 'px';
      }
    }

    function reset() {
      state.knobX = 0;
      state.dragging = false;
      state.moved = false;
      state.activePointerId = null;
      render();
    }

    function measureTrack() {
      if (!trackEl) return;
      const rect = trackEl.getBoundingClientRect();
      state.trackWidth = rect && rect.width ? rect.width : trackEl.clientWidth || 0;
      if (state.knobX > maxKnobX()) state.knobX = maxKnobX();
      render();
    }

    function onPointerMove(event) {
      if (!state.dragging) return;
      if (event.pointerId !== undefined && event.pointerId !== state.activePointerId) return;
      const delta = event.clientX - dragStartX;
      const next = SL.clamp(dragStartKnobX + delta, 0, maxKnobX());
      if (next !== state.knobX || delta !== 0) state.moved = true;
      state.knobX = next;
      render();
    }

    function unbindDrag() {
      window.removeEventListener('pointermove', onPointerMove);
      window.removeEventListener('pointerup', onPointerUp);
      window.removeEventListener('pointercancel', onPointerCancel);
    }

    function releaseCapture(pointerId) {
      if (knobEl.releasePointerCapture && pointerId !== undefined) {
        try {
          if (typeof knobEl.hasPointerCapture !== 'function' || knobEl.hasPointerCapture(pointerId)) {
            knobEl.releasePointerCapture(pointerId);
          }
        } catch (e) {
          /* ignore */
        }
      }
    }

    function onPointerUp(event) {
      if (!state.dragging) return;
      unbindDrag();
      releaseCapture(event.pointerId);
      state.dragging = false;
      state.activePointerId = null;
      if (state.moved) {
        const x = SL.calcCaptchaX(state.knobX, maxKnobX(), maxPieceX());
        if (opts.onConfirm) opts.onConfirm(x);
      }
      render();
    }

    function onPointerCancel(event) {
      if (!state.dragging) return;
      unbindDrag();
      releaseCapture(event.pointerId);
      reset();
    }

    knobEl.addEventListener('pointerdown', function (event) {
      if (!isReady() || state.dragging) return;
      if (event.pointerType === 'mouse' && event.button !== 0) return;
      measureTrack();
      state.dragging = true;
      state.moved = false;
      dragStartX = event.clientX;
      dragStartKnobX = state.knobX;
      state.activePointerId = event.pointerId === undefined ? 0 : event.pointerId;
      window.addEventListener('pointermove', onPointerMove);
      window.addEventListener('pointerup', onPointerUp);
      window.addEventListener('pointercancel', onPointerCancel);
      if (knobEl.setPointerCapture && event.pointerId !== undefined) {
        try {
          knobEl.setPointerCapture(event.pointerId);
        } catch (e) {
          /* ignore */
        }
      }
      event.preventDefault();
      render();
    });

    bgEl.addEventListener('error', function () {
      state.loadFailed = true;
      render();
    });
    pieceEl.addEventListener('error', function () {
      state.loadFailed = true;
      render();
    });
    refresHandler();
    function refresHandler() {
      const trigger = function () {
        if (state.loading) return;
        if (opts.onRefresh) opts.onRefresh();
      };
      refreshEl.addEventListener('click', trigger);
      retryEl.addEventListener('click', trigger);
    }
    window.addEventListener('resize', measureTrack);
    measureTrack();

    return {
      reset: reset,
      setLoading: function (loading) {
        state.loading = loading;
        render();
      },
      setCaptcha: function (captcha) {
        state.captchaKey = (captcha && captcha.captchaKey) || '';
        state.bgSrc = SL.normalizeCaptchaImage(captcha && captcha.bgImage);
        state.pieceSrc = SL.normalizeCaptchaImage(captcha && captcha.pieceImage);
        state.bgWidth = Number(captcha && captcha.bgWidth) || 300;
        state.bgHeight = Number(captcha && captcha.bgHeight) || 160;
        state.pieceSize = Number(captcha && captcha.pieceSize) || 46;
        state.pieceY = Number(captcha && captcha.pieceY) || 0;
        state.loadFailed = false;
        reset();
      },
      clear: function () {
        state.captchaKey = '';
        state.bgSrc = '';
        state.pieceSrc = '';
        reset();
      }
    };
  };
})();
