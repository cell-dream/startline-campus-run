/* 公共脚本：常量、状态字典、格式化、Toast/确认框/弹窗、表格/分页、表单校验、开场幕布 */
(function () {
  const SL = (window.SL = window.SL || {});

  /* ========== 常量（constants/dictionary.js） ========== */
  SL.ROLE = Object.freeze({ STUDENT: 0, ADMIN: 1, REFEREE: 2 });
  SL.USER_STATUS = Object.freeze({ DISABLED: 0, NORMAL: 1 });
  SL.EVENT_TYPE = Object.freeze({ ROAD_RACE: 1, SPORTS_MEET: 2, RUN: 3, FITNESS: 4 });
  SL.EVENT_STATUS = Object.freeze({ DRAFT: 0, PUBLISHED: 1, FINISHED: 2, OFFLINE: 3 });
  SL.REGISTRATION_STATUS = Object.freeze({ PENDING: 0, APPROVED: 1, REJECTED: 2, WITHDRAWN: 3 });
  SL.RECHECK_STATUS = Object.freeze({ UNCHECKED: 0, PASSED: 1, FAILED: 2 });
  SL.CHECKIN_STATUS = Object.freeze({ NOT_CHECKED_IN: 0, CHECKED_IN: 1 });
  SL.RESULT_STATUS = Object.freeze({ DNF: 0, FINISHED: 1, DNS: 2 });
  SL.MEET_ITEM_TYPE = Object.freeze({ TRACK: 0, FIELD: 1 });
  SL.SCHEDULE_STATUS = Object.freeze({ PENDING: 0, SCHEDULED: 1, IN_PROGRESS: 2, FINISHED: 3 });
  SL.RUN_RECORD_STATUS = Object.freeze({ PENDING: 0, APPROVED: 1, REJECTED: 2, ANOMALY: 3 });
  SL.ANOMALY_TYPE = Object.freeze({ NONE: 0, PACE_OUT_OF_RANGE: 1, CHECKPOINT_MISMATCH: 2, DISTANCE_OUT_OF_RANGE: 3, TIME_WINDOW_INVALID: 4 });
  SL.ANOMALY_HANDLE_STATUS = Object.freeze({ PENDING: 0, INVALIDATED: 1, RESTORED: 2 });
  SL.FITNESS_RECORD_STATUS = Object.freeze({ VALID: 1, RETAKE_PENDING: 2, EXEMPT: 3 });
  SL.FITNESS_ELIGIBILITY_STATUS = Object.freeze({ NOT_APPLIED: 0, PENDING: 1, APPROVED: 2, REJECTED: 3 });
  SL.NOTICE_STATUS = Object.freeze({ DRAFT: 0, PUBLISHED: 1, OFFLINE: 2 });
  SL.FEEDBACK_STATUS = Object.freeze({ PENDING: 0, REPLIED: 1, CLOSED: 2 });

  /* ========== 状态元数据（constants/statusMeta.js） ========== */
  SL.STATUS_GROUPS = {
    role: { 0: { label: '学生', tone: 'info' }, 1: { label: '管理员', tone: 'success' }, 2: { label: '裁判/录入员', tone: 'warning' } },
    userStatus: { 0: { label: '禁用', tone: 'danger' }, 1: { label: '正常', tone: 'success' } },
    gender: { 0: { label: '未知', tone: 'info' }, 1: { label: '男', tone: 'primary' }, 2: { label: '女', tone: 'success' } },
    genderLimit: { 0: { label: '不限', tone: 'info' }, 1: { label: '限男', tone: 'primary' }, 2: { label: '限女', tone: 'success' } },
    eventType: { 1: { label: '路跑', tone: 'primary' }, 2: { label: '运动会', tone: 'warning' }, 3: { label: '阳光长跑', tone: 'success' }, 4: { label: '体测', tone: 'info' } },
    eventStatus: { 0: { label: '草稿', tone: 'info' }, 1: { label: '已发布', tone: 'success' }, 2: { label: '已结束', tone: 'info' }, 3: { label: '已下架', tone: 'danger' } },
    groupStatus: { 0: { label: '已停用', tone: 'info' }, 1: { label: '启用', tone: 'success' } },
    registrationStatus: { 0: { label: '待审核', tone: 'warning' }, 1: { label: '已通过', tone: 'success' }, 2: { label: '已驳回', tone: 'danger' }, 3: { label: '已退赛', tone: 'info' }, 4: { label: '取消待审核', tone: 'warning' } },
    recheckStatus: { 0: { label: '未复核', tone: 'info' }, 1: { label: '复核通过', tone: 'success' }, 2: { label: '复核不通过', tone: 'danger' } },
    checkinStatus: { 0: { label: '未签到', tone: 'info' }, 1: { label: '已签到', tone: 'success' } },
    resultStatus: { 0: { label: '未完赛', tone: 'warning' }, 1: { label: '完赛', tone: 'success' }, 2: { label: '弃赛', tone: 'danger' } },
    published: { 0: { label: '未公示', tone: 'info' }, 1: { label: '已公示', tone: 'success' } },
    meetItemType: { 0: { label: '径赛', tone: 'primary' }, 1: { label: '田赛', tone: 'warning' } },
    scheduleStatus: { 0: { label: '待编排', tone: 'info' }, 1: { label: '已编排', tone: 'success' }, 2: { label: '进行中', tone: 'warning' }, 3: { label: '已结束', tone: 'info' } },
    round: { 0: { label: '预赛', tone: 'info' }, 1: { label: '决赛', tone: 'warning' } },
    runRecordStatus: { 0: { label: '待审核', tone: 'warning' }, 1: { label: '通过', tone: 'success' }, 2: { label: '驳回', tone: 'danger' }, 3: { label: '异常待处理', tone: 'danger' } },
    anomalyType: { 0: { label: '无', tone: 'info' }, 1: { label: '配速超阈', tone: 'danger' }, 2: { label: '打卡缺序', tone: 'danger' }, 3: { label: '里程超限', tone: 'danger' }, 4: { label: '时间窗异常', tone: 'danger' } },
    anomalyHandleStatus: { 0: { label: '待处理', tone: 'warning' }, 1: { label: '已判定无效', tone: 'info' }, 2: { label: '已恢复待审核', tone: 'success' } },
    taskStatus: { 0: { label: '停用', tone: 'info' }, 1: { label: '启用', tone: 'success' } },
    routeStatus: { 0: { label: '停用', tone: 'info' }, 1: { label: '启用', tone: 'success' } },
    fitnessRecordStatus: { 1: { label: '有效', tone: 'success' }, 2: { label: '待补测', tone: 'warning' }, 3: { label: '免测', tone: 'info' } },
    eligibilityStatus: { 0: { label: '未申请', tone: 'info' }, 1: { label: '待审核', tone: 'warning' }, 2: { label: '已通过', tone: 'success' }, 3: { label: '不通过', tone: 'danger' }, 4: { label: '已关闭', tone: 'info' } },
    noticeStatus: { 0: { label: '草稿', tone: 'info' }, 1: { label: '已发布', tone: 'success' }, 2: { label: '已下线', tone: 'danger' } },
    feedbackStatus: { 0: { label: '待处理', tone: 'warning' }, 1: { label: '已回复', tone: 'success' }, 2: { label: '已关闭', tone: 'info' } }
  };

  SL.statusMeta = function (type, value) {
    const group = SL.STATUS_GROUPS[type];
    const key = value === null || value === undefined ? '' : String(value);
    if (group && group[key]) return group[key];
    return { label: '—', tone: 'info' };
  };

  SL.statusLabel = function (type, value) {
    return SL.statusMeta(type, value).label;
  };

  SL.statusOptions = function (type) {
    const group = SL.STATUS_GROUPS[type] || {};
    return Object.keys(group).map(function (value) {
      return { value: Number(value), label: group[value].label };
    });
  };

  SL.statusTag = function (type, value) {
    const meta = SL.statusMeta(type, value);
    return '<span class="el-tag el-tag--small el-tag--' + meta.tone + '">' + SL.esc(meta.label) + '</span>';
  };

  /* ========== 基础工具 ========== */
  SL.esc = function (value) {
    if (value === null || value === undefined) return '';
    return String(value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  };

  SL.EMPTY_TEXT = '—';

  SL.toList = function (data) {
    if (Array.isArray(data)) return data;
    if (!data || typeof data !== 'object') return [];
    const candidates = [data.list, data.records, data.rows, data.items];
    for (let i = 0; i < candidates.length; i += 1) {
      if (Array.isArray(candidates[i])) return candidates[i];
    }
    return [];
  };

  /** 按比赛项目（itemId/itemName）分组，保持原顺序，用于赛程和成绩分项目展示。 */
  SL.groupByItem = function (rows) {
    const groups = [];
    const map = new Map();
    (rows || []).forEach(function (row) {
      const key = row && row.itemId !== undefined && row.itemId !== null
        ? 'id:' + row.itemId
        : 'name:' + ((row && (row.itemName || row.item)) || '未命名项目');
      let group = map.get(key);
      if (!group) {
        group = {
          itemId: row ? row.itemId : null,
          itemName: (row && (row.itemName || row.item)) || '未命名项目',
          rows: []
        };
        map.set(key, group);
        groups.push(group);
      }
      group.rows.push(row);
    });
    return groups;
  };

  SL.compactParams = function (params) {
    const result = {};
    if (!params) return result;
    Object.keys(params).forEach(function (key) {
      const value = params[key];
      if (value === '' || value === null || value === undefined) return;
      result[key] = value;
    });
    return result;
  };

  SL.pickValue = function (source, keys) {
    if (!source) return undefined;
    for (let i = 0; i < keys.length; i += 1) {
      const value = source[keys[i]];
      if (value !== undefined && value !== null) return value;
    }
    return undefined;
  };

  /* ========== 格式化（utils/format.js） ========== */
  function pad2(value) {
    return String(value).padStart(2, '0');
  }

  SL.formatDateTime = function (value, withSeconds) {
    if (!value) return SL.EMPTY_TEXT;
    const date = value instanceof Date ? value : new Date(String(value).replace(/-/g, '/').replace('T', ' '));
    if (Number.isNaN(date.getTime())) {
      const parsed = new Date(value);
      if (Number.isNaN(parsed.getTime())) return SL.EMPTY_TEXT;
      return SL.formatDateTime(parsed, withSeconds);
    }
    const datePart = date.getFullYear() + '-' + pad2(date.getMonth() + 1) + '-' + pad2(date.getDate());
    const timePart = pad2(date.getHours()) + ':' + pad2(date.getMinutes());
    return withSeconds ? datePart + ' ' + timePart + ':' + pad2(date.getSeconds()) : datePart + ' ' + timePart;
  };

  SL.formatPace = function (seconds) {
    const value = Number(seconds);
    if (!Number.isFinite(value) || value < 0) return SL.EMPTY_TEXT;
    const rounded = Math.round(value);
    return Math.floor(rounded / 60) + "'" + pad2(rounded % 60) + '"';
  };

  SL.formatRaceTime = function (seconds) {
    const value = Number(seconds);
    if (!Number.isFinite(value) || value < 0) return SL.EMPTY_TEXT;
    const totalHundredths = Math.round(value * 100);
    const minutes = Math.floor(totalHundredths / 6000);
    const secondsPart = ((totalHundredths % 6000) / 100).toFixed(2);
    return minutes + "'" + secondsPart.padStart(5, '0') + '"';
  };

  SL.parseRaceTime = function (text) {
    if (typeof text !== 'string') return null;
    const normalized = text.trim().replace(/["”″]/g, '').replace(/[′’]/g, "'");
    const match = /^(\d+)[':](\d{1,2})(?:\.(\d{1,2}))?$/.exec(normalized);
    if (!match) return null;
    const minutes = Number(match[1]);
    const seconds = Number(match[2]);
    if (seconds >= 60) return null;
    const fraction = match[3] || '';
    const hundredths = fraction ? Number(fraction.padEnd(2, '0')) : 0;
    return Number((minutes * 60 + seconds + hundredths / 100).toFixed(2));
  };

  SL.formatDuration = function (seconds) {
    const value = Number(seconds);
    if (!Number.isFinite(value) || value < 0) return SL.EMPTY_TEXT;
    const total = Math.round(value);
    const minutes = Math.floor(total / 60);
    const rest = total % 60;
    return minutes + '分' + String(rest).padStart(2, '0') + '秒';
  };

  SL.formatTerm = function (term) {
    if (!term) return SL.EMPTY_TEXT;
    const match = /^(\d{4})-(\d{4})-([12])$/.exec(String(term));
    if (!match) return String(term);
    return match[1] + '-' + match[2] + ' 学年第 ' + match[3] + ' 学期';
  };

  /* ========== 校验工具（utils/validate.js） ========== */
  SL.PHONE_PATTERN = /^1[3-9]\d{9}$/;
  SL.STUDENT_NO_PATTERN = /^[A-Za-z0-9]{4,20}$/;
  SL.isPhone = function (value) {
    return value !== null && value !== undefined && String(value).trim() !== '' && SL.PHONE_PATTERN.test(String(value).trim());
  };
  SL.isStudentNo = function (value) {
    return value !== null && value !== undefined && String(value).trim() !== '' && SL.STUDENT_NO_PATTERN.test(String(value).trim());
  };
  SL.isLongitude = function (value) {
    if (value === null || value === undefined || value === '') return false;
    const n = Number(value);
    return Number.isFinite(n) && n >= -180 && n <= 180;
  };
  SL.isLatitude = function (value) {
    if (value === null || value === undefined || value === '') return false;
    const n = Number(value);
    return Number.isFinite(n) && n >= -90 && n <= 90;
  };

  /* ========== Toast（ElMessage 复刻） ========== */
  SL.toast = function (msg, type) {
    const container = SL._toastContainer();
    const div = document.createElement('div');
    div.className = 'el-message el-message--' + (type || 'info');
    div.textContent = msg || '';
    container.appendChild(div);
    setTimeout(function () {
      div.style.transition = 'opacity .25s ease, transform .25s ease';
      div.style.opacity = '0';
      div.style.transform = 'translateY(-12px)';
      setTimeout(function () {
        div.remove();
      }, 260);
    }, 2600);
  };
  SL._toastContainer = function () {
    let el = document.getElementById('sl-toast-container');
    if (!el) {
      el = document.createElement('div');
      el.id = 'sl-toast-container';
      el.className = 'sl-toast-container';
      document.body.appendChild(el);
    }
    return el;
  };

  /* ========== 加载态 ========== */
  SL.setLoading = function (el, loading) {
    if (!el) return;
    if (loading) el.classList.add('sl-loading');
    else el.classList.remove('sl-loading');
  };

  /* ========== 弹窗 / 确认框 ========== */
  SL.openDialog = function (options) {
    const opts = Object.assign({ title: '', width: '520px', html: '', footerHtml: '', dialogClass: '', closeOnClickModal: true }, options || {});
    const overlay = document.createElement('div');
    overlay.className = 'el-overlay';
    overlay.innerHTML =
      '<div class="el-dialog ' + SL.esc(opts.dialogClass) + '" style="width:' + SL.esc(opts.width) + '">' +
      '<div class="el-dialog__header"><span>' + SL.esc(opts.title) + '</span>' +
      '<button type="button" class="el-dialog__headerbtn" data-dialog-close>&times;</button></div>' +
      '<div class="el-dialog__body">' + (opts.html || '') + '</div>' +
      (opts.footerHtml ? '<div class="el-dialog__footer">' + opts.footerHtml + '</div>' : '') +
      '</div>';
    document.body.appendChild(overlay);
    const dialog = overlay.querySelector('.el-dialog');
    const body = overlay.querySelector('.el-dialog__body');
    const footer = overlay.querySelector('.el-dialog__footer');
    function close() {
      overlay.remove();
      if (opts.onClose) opts.onClose();
    }
    overlay.addEventListener('click', function (event) {
      if (event.target === overlay && opts.closeOnClickModal) close();
      if (event.target.closest('[data-dialog-close]')) close();
    });
    window.addEventListener('keydown', function onKey(event) {
      if (event.key === 'Escape' && document.body.contains(overlay)) close();
    });
    return { overlay: overlay, dialog: dialog, body: body, footer: footer, close: close };
  };

  SL.openDrawer = function (options) {
    const opts = Object.assign({ title: '', size: '420px', html: '' }, options || {});
    const overlay = document.createElement('div');
    overlay.className = 'el-overlay is-drawer';
    overlay.innerHTML =
      '<div class="el-drawer" style="width:' + SL.esc(opts.size) + '">' +
      '<div class="el-drawer__header"><span>' + SL.esc(opts.title) + '</span>' +
      '<button type="button" class="el-dialog__headerbtn" data-drawer-close>&times;</button></div>' +
      '<div class="el-drawer__body">' + (opts.html || '') + '</div></div>';
    document.body.appendChild(overlay);
    function close() {
      overlay.remove();
    }
    overlay.addEventListener('click', function (event) {
      if (event.target === overlay || event.target.closest('[data-drawer-close]')) close();
    });
    return { overlay: overlay, close: close };
  };

  SL.confirm = function (message, options) {
    const opts = Object.assign({ title: '操作确认', confirmText: '确定', cancelText: '取消', type: 'warning' }, options || {});
    return new Promise(function (resolve) {
      let decided = false;
      const dlg = SL.openDialog({
        title: opts.title,
        width: '420px',
        html:
          '<div class="inline-flex" style="align-items:flex-start;gap:10px">' +
          '<span style="display:inline-flex;width:22px;height:22px;border-radius:50%;background:#e6a23c;color:#fff;font-weight:700;align-items:center;justify-content:center;flex:0 0 auto">!</span>' +
          '<span>' + SL.esc(message) + '</span></div>',
        footerHtml:
          '<button type="button" class="el-button" data-confirm-cancel>' + SL.esc(opts.cancelText) + '</button>' +
          '<button type="button" class="el-button el-button--primary" data-confirm-ok>' + SL.esc(opts.confirmText) + '</button>',
        onClose: function () {
          if (!decided) resolve(false);
        }
      });
      dlg.footer.querySelector('[data-confirm-cancel]').addEventListener('click', function () {
        decided = true;
        dlg.close();
        resolve(false);
      });
      dlg.footer.querySelector('[data-confirm-ok]').addEventListener('click', function () {
        decided = true;
        dlg.close();
        resolve(true);
      });
    });
  };

  SL.confirmAction = async function (message, action, options) {
    const ok = await SL.confirm(message, options);
    if (!ok) return;
    try {
      await action();
    } catch (e) {
      // 业务错误提示由 api 层统一处理
    }
  };

  /* ========== 表格 / 分页 ========== */
  SL.renderTable = function (container, options) {
    if (!container) return;
    const opts = Object.assign({ columns: [], rows: [], loading: false, emptyText: '暂无数据' }, options || {});
    SL.setLoading(container, opts.loading);
    const head =
      '<thead><tr>' +
      opts.columns
        .map(function (col) {
          const cls = [
            col.align === 'right' ? 'is-right' : '',
            col.align === 'center' ? 'is-center' : '',
            col.fixed === 'right' ? 'is-fixed-right' : ''
          ]
            .filter(Boolean)
            .join(' ');
          const style = col.width ? ' style="width:' + col.width + '"' : '';
          return '<th class="' + cls + '"' + style + '>' + SL.esc(col.label || '') + '</th>';
        })
        .join('') +
      '</tr></thead>';
    let body;
    if (!opts.rows.length) {
      body =
        '<tbody><tr><td class="el-table__empty" colspan="' +
        Math.max(1, opts.columns.length) +
        '">' +
        SL.esc(opts.emptyText || '暂无数据') +
        '</td></tr></tbody>';
    } else {
      body =
        '<tbody>' +
        opts.rows
          .map(function (row, index) {
            return (
              '<tr>' +
              opts.columns
                .map(function (col) {
                  const cls = [
                    col.align === 'right' ? 'is-right' : '',
                    col.align === 'center' ? 'is-center' : '',
                    col.fixed === 'right' ? 'is-fixed-right' : ''
                  ]
                    .filter(Boolean)
                    .join(' ');
                  let content;
                  if (typeof col.render === 'function') content = col.render(row, index);
                  else {
                    const raw = col.key ? row[col.key] : '';
                    content = raw === null || raw === undefined || raw === '' ? '—' : SL.esc(raw);
                  }
                  return '<td class="' + cls + '">' + content + '</td>';
                })
                .join('') +
              '</tr>'
            );
          })
          .join('') +
        '</tbody>';
    }
    container.innerHTML = '<table>' + head + body + '</table>';
  };

  SL.renderPagination = function (container, options) {
    if (!container) return;
    const page = Math.max(1, Number(options.page) || 1);
    const size = Number(options.size) || 10;
    const total = Number(options.total) || 0;
    const pages = Math.max(1, Math.ceil(total / size));
    const sizes = options.pageSizes || [10, 20, 50];
    let pagerHtml = '';
    const start = Math.max(1, page - 2);
    const end = Math.min(pages, start + 4);
    for (let p = start; p <= end; p += 1) {
      pagerHtml +=
        '<button type="button" class="el-pagination__btn' +
        (p === page ? ' is-active' : '') +
        '" data-page="' +
        p +
        '">' +
        p +
        '</button>';
    }
    container.innerHTML =
      '<div class="el-pagination">' +
      '<span class="el-pagination__total">共 ' + total + ' 条</span>' +
      '<select class="el-select" data-page-size>' +
      sizes
        .map(function (item) {
          return '<option value="' + item + '"' + (item === size ? ' selected' : '') + '>' + item + '条/页</option>';
        })
        .join('') +
      '</select>' +
      '<button type="button" class="el-pagination__btn" data-page="' + (page - 1) + '"' + (page <= 1 ? ' disabled' : '') + '>‹</button>' +
      pagerHtml +
      '<button type="button" class="el-pagination__btn" data-page="' + (page + 1) + '"' + (page >= pages ? ' disabled' : '') + '>›</button>' +
      '<span class="el-pagination__jump">前往<input type="number" min="1" max="' + pages + '" data-page-jump value="' + page + '">页</span>' +
      '</div>';
    container.querySelectorAll('[data-page]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        const next = Number(btn.getAttribute('data-page'));
        if (!btn.disabled && next >= 1 && next <= pages && next !== page) {
          options.onChange({ page: next, size: size });
        }
      });
    });
    const sizeSelect = container.querySelector('[data-page-size]');
    sizeSelect.addEventListener('change', function () {
      options.onChange({ page: 1, size: Number(sizeSelect.value) });
    });
    const jump = container.querySelector('[data-page-jump]');
    jump.addEventListener('change', function () {
      let next = Math.floor(Number(jump.value) || 1);
      next = Math.min(Math.max(next, 1), pages);
      if (next !== page) options.onChange({ page: next, size: size });
    });
  };

  SL.createList = function (options) {
    const opts = Object.assign(
      { initialQuery: {}, pageSize: 10, columns: [], tableEl: null, pagerEl: null, emptyText: '暂无数据', immediate: true, fetcher: null, transform: null },
      options || {}
    );
    const state = {
      loading: false,
      rows: [],
      total: 0,
      page: 1,
      size: opts.pageSize,
      query: Object.assign({}, opts.initialQuery)
    };

    function render() {
      if (opts.tableEl) {
        SL.renderTable(opts.tableEl, {
          columns: opts.columns,
          rows: state.rows,
          loading: state.loading,
          emptyText: opts.emptyText
        });
      }
      if (opts.pagerEl) {
        SL.renderPagination(opts.pagerEl, {
          page: state.page,
          size: state.size,
          total: state.total,
          onChange: function (next) {
            state.page = next.page;
            state.size = next.size;
            load();
          }
        });
      }
    }

    async function load() {
      state.loading = true;
      render();
      try {
        const params = Object.assign({}, state.query, { page: state.page, size: state.size });
        const data = await opts.fetcher(params);
        let rows = Array.isArray(data && data.list)
          ? data.list
          : Array.isArray(data && data.records)
            ? data.records
            : Array.isArray(data && data.rows)
              ? data.rows
              : Array.isArray(data && data.items)
                ? data.items
                : Array.isArray(data)
                  ? data
                  : [];
        if (opts.transform) rows = opts.transform(rows);
        state.rows = rows;
        state.total = Number((data && (data.total !== undefined ? data.total : data.totalCount)) || rows.length) || 0;
        return data;
      } catch (e) {
        state.rows = [];
        state.total = 0;
        return null;
      } finally {
        state.loading = false;
        render();
        if (opts.onLoaded) opts.onLoaded(state.rows);
      }
    }

    function search() {
      state.page = 1;
      return load();
    }

    function reset() {
      Object.assign(state.query, opts.initialQuery);
      state.page = 1;
      return load();
    }

    render();
    if (opts.immediate !== false) load();

    return { state: state, load: load, search: search, reset: reset, render: render };
  };

  /* ========== 表单校验 ========== */
  SL.ruleError = function (input, rule, value) {
    if (!rule) return '';
    if (rule.required && (value === null || value === undefined || String(value).trim() === '')) {
      return rule.message || '必填项';
    }
    if (rule.pattern && value !== '' && value !== null && value !== undefined && !rule.pattern.test(String(value))) {
      return rule.message || '格式不正确';
    }
    if (rule.min !== undefined && String(value || '').length < rule.min) {
      return rule.message || '长度不足';
    }
    if (rule.max !== undefined && String(value || '').length > rule.max) {
      return rule.message || '长度超出';
    }
    if (typeof rule.validator === 'function') {
      const msg = rule.validator(value);
      if (msg) return msg;
    }
    return '';
  };

  SL.fieldValue = function (root, name) {
    const safe = root.querySelector('[name="' + name + '"]');
    if (!safe) return '';
    if (safe.type === 'checkbox') return safe.checked ? (safe.value === 'on' ? true : safe.value) : false;
    if (safe.type === 'radio') {
      const checked = root.querySelector('[name="' + name + '"]:checked');
      return checked ? checked.value : '';
    }
    return safe.value;
  };

  SL.bindForm = function (root, rules, onSubmit) {
    if (!root) return {};
    function fieldEl(name) {
      return root.querySelector('[name="' + name + '"]');
    }
    function clearError(name) {
      const field = fieldEl(name);
      if (!field) return;
      const item = field.closest('.el-form-item');
      if (!item) return;
      item.classList.remove('is-error');
      const err = item.querySelector('.el-form-item__error');
      if (err) err.remove();
    }
    function showError(name, msg) {
      const field = fieldEl(name);
      if (!field) return;
      const item = field.closest('.el-form-item');
      if (!item) return;
      item.classList.add('is-error');
      let err = item.querySelector('.el-form-item__error');
      if (!err) {
        err = document.createElement('div');
        err.className = 'el-form-item__error';
        const content = item.querySelector('.el-form-item__content') || item;
        content.appendChild(err);
      }
      err.textContent = msg;
    }
    function validateField(name) {
      const list = rules[name] || [];
      const value = SL.fieldValue(root, name);
      for (let i = 0; i < list.length; i += 1) {
        const msg = SL.ruleError(fieldEl(name), list[i], value);
        if (msg) {
          showError(name, msg);
          return false;
        }
      }
      clearError(name);
      return true;
    }
    function validate() {
      let ok = true;
      Object.keys(rules).forEach(function (name) {
        if (!validateField(name)) ok = false;
      });
      return ok;
    }
    root.querySelectorAll('[name]').forEach(function (input) {
      const name = input.getAttribute('name');
      if (!rules[name]) return;
      input.addEventListener('blur', function () {
        validateField(name);
      });
      input.addEventListener('input', function () {
        clearError(name);
      });
      input.addEventListener('change', function () {
        clearError(name);
      });
    });
    if (onSubmit) {
      const submitBtn = root.querySelector('[data-submit-form]');
      if (submitBtn) {
        submitBtn.addEventListener('click', function () {
          if (validate()) onSubmit();
        });
      }
    }
    return { validate: validate, validateField: validateField, clearError: clearError };
  };

  SL.readForm = function (root, names) {
    const data = {};
    names.forEach(function (name) {
      data[name] = SL.fieldValue(root, name);
    });
    return data;
  };

  /* 输入数字控件步进 */
  document.addEventListener('click', function (event) {
    const btn = event.target.closest('.el-input-number__increase,.el-input-number__decrease');
    if (!btn) return;
    const wrap = btn.closest('.el-input-number');
    const input = wrap && wrap.querySelector('input');
    if (!input) return;
    const step = Number(wrap.getAttribute('data-step') || input.getAttribute('step') || 1);
    const dir = btn.classList.contains('el-input-number__increase') ? 1 : -1;
    const min = input.getAttribute('min') !== null ? Number(input.getAttribute('min')) : -Infinity;
    const max = input.getAttribute('max') !== null ? Number(input.getAttribute('max')) : Infinity;
    let value = Number(input.value || 0) + dir * step;
    value = Math.min(Math.max(value, min), max);
    const precision = Number(wrap.getAttribute('data-precision'));
    input.value = Number.isFinite(precision) && wrap.getAttribute('data-precision') !== null ? value.toFixed(precision) : String(value);
    input.dispatchEvent(new Event('input', { bubbles: true }));
    input.dispatchEvent(new Event('change', { bubbles: true }));
  });

  /* ========== 批量导入弹窗（ImportDialog 复刻） ========== */
  SL.openImportDialog = function (opts) {
    const options = Object.assign({ title: '批量导入', tip: '仅支持 .xlsx 文件，大小不超过 5MB', templateName: '导入模板.xlsx', downloadTemplate: null, submitImport: null, onImported: null }, opts || {});
    let file = null;
    let importing = false;
    const dlg = SL.openDialog({
      title: options.title,
      width: '640px',
      html:
        '<div class="import-dialog">' +
        '<p class="import-dialog__tip">' + SL.esc(options.tip) + '</p>' +
        '<div class="import-dialog__actions">' +
        (options.downloadTemplate ? '<button type="button" class="el-button" id="import-download">下载模板</button>' : '') +
        '<label class="el-upload"><input type="file" id="import-file" accept=".xlsx,.xls" /><span class="el-button el-button--primary is-plain">选择 Excel 文件</span></label>' +
        '<span class="upload-file__name" id="import-file-name" hidden></span>' +
        '</div>' +
        '<div class="import-dialog__receipt" id="import-receipt" hidden></div>' +
        '</div>',
      footerHtml:
        '<button type="button" class="el-button" data-dialog-close>关闭</button>' +
        '<button type="button" class="el-button el-button--primary" id="import-submit">开始导入</button>'
    });
    const receiptEl = dlg.body.querySelector('#import-receipt');
    const nameEl = dlg.body.querySelector('#import-file-name');
    const fileInput = dlg.body.querySelector('#import-file');
    const downloadBtn = dlg.body.querySelector('#import-download');
    const submitBtn = dlg.footer.querySelector('#import-submit');

    if (downloadBtn) {
      downloadBtn.addEventListener('click', async function () {
        try {
          const resp = await options.downloadTemplate();
          SL.api.saveBlob(resp, options.templateName);
        } catch (e) {
          SL.toast('模板下载失败，请稍后重试', 'error');
        }
      });
    }
    fileInput.addEventListener('change', function () {
      const raw = fileInput.files && fileInput.files[0];
      if (!raw) return;
      const name = raw.name.toLowerCase();
      if (!name.endsWith('.xlsx') && !name.endsWith('.xls')) {
        SL.toast('文件类型不合规，仅支持：.xlsx,.xls', 'error');
        fileInput.value = '';
        return;
      }
      if (raw.size > 5 * 1024 * 1024) {
        SL.toast('文件大小不能超过 5MB', 'error');
        fileInput.value = '';
        return;
      }
      file = raw;
      nameEl.textContent = raw.name;
      nameEl.hidden = false;
      receiptEl.hidden = true;
    });
    submitBtn.addEventListener('click', async function () {
      if (!file) {
        SL.toast('请先选择要导入的文件', 'warning');
        return;
      }
      if (importing) return;
      importing = true;
      SL.setLoading(submitBtn, true);
      try {
        const data = await options.submitImport(file);
        const failures = data && Array.isArray(data.failures) ? data.failures : [];
        const total = Number((data && data.total) || 0);
        const success = Number((data && data.success) || 0);
        receiptEl.hidden = false;
        receiptEl.innerHTML =
          '<div class="el-alert el-alert--' + (failures.length > 0 ? 'warning' : 'success') + '"><span>共 ' + total + ' 条，成功 ' + success + ' 条，失败 ' + failures.length + ' 条</span></div>' +
          (failures.length
            ? '<table class="el-descriptions__table" style="margin-top:10px"><thead><tr><th style="width:80px">行号</th><th>失败原因</th></tr></thead><tbody>' +
              failures.map(function (f) { return '<tr><td>' + SL.esc(f.row) + '</td><td>' + SL.esc(f.reason) + '</td></tr>'; }).join('') +
              '</tbody></table>'
            : '');
        SL.toast('导入处理完成', 'success');
        if (options.onImported) options.onImported({ total: total, success: success, failures: failures });
      } catch (e) {
        /* 统一提示 */
      } finally {
        importing = false;
        SL.setLoading(submitBtn, false);
      }
    });
  };

  /* ========== 头部退出登录 ========== */
  SL.logout = async function () {
    try {
      await SL.api.post('/auth/logout', {});
    } catch (e) {
      // 忽略退出接口异常
    }
    SL.toast('已退出登录', 'success');
    location.href = SL.ctx() + '/login';
  };

  document.addEventListener('click', function (event) {
    if (event.target.closest('[data-logout]')) {
      event.preventDefault();
      SL.logout();
    }
  });

  /* ========== 开场幕布（登录后主页播放一次） ========== */
  SL.playIntro = function () {
    let pending = false;
    try {
      pending = sessionStorage.getItem('startline_intro_pending') === '1';
      sessionStorage.removeItem('startline_intro_pending');
    } catch (e) {
      pending = false;
    }
    if (!pending) return;
    const reduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const small = window.matchMedia && window.matchMedia('(max-width: 768px)').matches;
    if (reduced || small) return;
    const overlay = document.createElement('div');
    overlay.className = 'intro-curtain';
    overlay.setAttribute('role', 'dialog');
    overlay.setAttribute('aria-label', '开场动画');
    overlay.innerHTML =
      '<div class="intro-curtain__panel intro-curtain__panel--a" aria-hidden="true"></div>' +
      '<div class="intro-curtain__panel intro-curtain__panel--b" aria-hidden="true"></div>' +
      '<div class="intro-curtain__content">' +
      '<button class="intro-curtain__skip" type="button">SKIP</button>' +
      '<div class="intro-curtain__inner"><div class="intro-curtain__marks">' +
      '<span class="intro-curtain__start"></span><span class="intro-curtain__line"></span>' +
      '<span class="intro-curtain__cursor"></span></div>' +
      '<div class="intro-curtain__tag">起跑，就现在。</div></div></div>';
    document.body.appendChild(overlay);
    const root = document.documentElement;
    const oldOverflow = root.style.overflow;
    root.style.overflow = 'hidden';
    const startEl = overlay.querySelector('.intro-curtain__start');
    const lineEl = overlay.querySelector('.intro-curtain__line');
    const tagEl = overlay.querySelector('.intro-curtain__tag');
    const marks = 'StartLine';
    let timers = [];
    let finished = false;
    function finish() {
      if (finished) return;
      finished = true;
      timers.forEach(clearTimeout);
      root.style.overflow = oldOverflow;
      overlay.remove();
    }
    function exit() {
      overlay.classList.add('intro-curtain--exit');
      setTimeout(finish, 620);
    }
    function type(index) {
      const text = marks.slice(0, Math.min(index, marks.length));
      startEl.textContent = text.slice(0, 5);
      lineEl.textContent = text.slice(5);
      if (index <= marks.length) {
        timers.push(setTimeout(function () {
          type(index + 1);
        }, 70));
      } else {
        timers.push(setTimeout(exit, 650));
      }
    }
    overlay.querySelector('.intro-curtain__skip').addEventListener('click', exit);
    timers.push(setTimeout(function () {
      tagEl.classList.add('intro-curtain__tag--show');
    }, 180));
    type(0);
    timers.push(setTimeout(finish, 6000));
  };

  document.addEventListener('DOMContentLoaded', function () {
    if (document.body && document.body.getAttribute('data-intro') === '1') {
      SL.playIntro();
    }
    initHeaderSubmenu();
  });

  /* 顶部管理员子菜单：悬停展开 + 点击固定展开，点击外部或 Esc 关闭 */
  function initHeaderSubmenu() {
    const submenus = Array.prototype.slice.call(document.querySelectorAll('.app-submenu'));
    if (!submenus.length) return;
    function setOpen(li, open) {
      li.classList.toggle('is-open', open);
      const title = li.querySelector('.app-submenu__title');
      if (title) title.setAttribute('aria-expanded', open ? 'true' : 'false');
      const menu = li.closest('.app-menu');
      if (menu) menu.classList.toggle('has-open', !!menu.querySelector('.app-submenu.is-open'));
    }
    function closeAll(except) {
      submenus.forEach(function (li) {
        if (li !== except) setOpen(li, false);
      });
    }
    submenus.forEach(function (li) {
      const title = li.querySelector('.app-submenu__title');
      if (!title) return;
      if (li.querySelector('.app-submenu__list .el-menu-item.is-active')) {
        li.classList.add('has-active');
      }
      title.setAttribute('role', 'button');
      title.setAttribute('tabindex', '0');
      title.setAttribute('aria-haspopup', 'true');
      title.setAttribute('aria-expanded', 'false');
      title.addEventListener('click', function (event) {
        event.preventDefault();
        event.stopPropagation();
        const next = !li.classList.contains('is-open');
        closeAll(li);
        setOpen(li, next);
      });
      title.addEventListener('keydown', function (event) {
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault();
          title.click();
        } else if (event.key === 'Escape') {
          setOpen(li, false);
        }
      });
      li.querySelectorAll('.app-submenu__list .el-menu-item').forEach(function (link) {
        link.addEventListener('click', function () {
          setOpen(li, false);
        });
      });
    });
    document.addEventListener('click', function (event) {
      if (event.target && event.target.closest && event.target.closest('.app-submenu')) return;
      closeAll(null);
    });
    document.addEventListener('keydown', function (event) {
      if (event.key === 'Escape') closeAll(null);
    });
  }
})();
