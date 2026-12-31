(function () {
  const SL = window.SL;
  const eventId = (window.STARTLINE && window.STARTLINE.pathId) || (/\/events\/(\d+)/.exec(location.pathname) || [])[1] || '';
  const tableEl = document.getElementById('group-table');
  const emptyEl = document.getElementById('detail-empty');
  const bodyEl = document.getElementById('detail-body');
  const titleEl = document.getElementById('detail-title');
  const alertEl = document.getElementById('reg-alert');
  const selectedEl = document.getElementById('selected-group');
  const submitBtn = document.getElementById('btn-submit-reg');
  const formEl = document.getElementById('reg-form');
  let eventInfo = null;
  let groups = [];
  let selectedGroupId = null;
  let submitting = false;

  function localDateText(date) {
    const y = date.getFullYear();
    const m = String(date.getMonth() + 1).padStart(2, '0');
    const d = String(date.getDate()).padStart(2, '0');
    return y + '-' + m + '-' + d;
  }

  function parseDateTime(value) {
    if (!value) return null;
    const parsed = new Date(String(value).replace(' ', 'T'));
    return isNaN(parsed.getTime()) ? null : parsed;
  }

  function registrationState() {
    if (!eventInfo) return { ok: false, message: '赛事不存在或已下架' };
    if (Number(eventInfo.status) !== 1) {
      return { ok: false, message: '当前赛事不在报名中状态，暂不可报名。' };
    }
    const now = new Date();
    const start = parseDateTime(eventInfo.signStart);
    const end = parseDateTime(eventInfo.signEnd);
    if (start && now < start) {
      return { ok: false, message: '报名尚未开始，请稍后再来。' };
    }
    if (end && now > end) {
      return { ok: false, message: '报名已截止，不能再提交报名。' };
    }
    if (eventInfo.eventDate) {
      const eventDate = String(eventInfo.eventDate).slice(0, 10);
      if (localDateText(now) >= eventDate) {
        return { ok: false, message: '比赛日期已到或已过，不能报名。' };
      }
    }
    return { ok: true, message: '' };
  }

  function canRegister() {
    return registrationState().ok;
  }

  function renderGroups() {
    const state = registrationState();
    const rows = groups.map(function (group) {
      const quota = Number(group.quota || 0);
      const signedCount = Number(group.signedCount || 0);
      const remaining = Math.max(0, quota - signedCount);
      const stopped = Number(group.status) === 0;
      const full = remaining <= 0;
      const selected = Number(selectedGroupId) === Number(group.id);
      let hint = '';
      if (stopped) hint = '已停用';
      else if (full) hint = '名额已满';
      else if (!state.ok) hint = state.message.replace(/。$/, '');
      return Object.assign({}, group, {
        remaining: remaining,
        disabled: !state.ok || stopped || full,
        selected: selected,
        hint: hint
      });
    });
    SL.renderTable(tableEl, {
      emptyText: '暂无可报名组别',
      rows: rows,
      columns: [
        { label: '组别', key: 'name' },
        { label: '距离(km)', width: '100px', align: 'right', render: function (r) { return SL.esc(r.distanceKm); } },
        { label: '名额', width: '80px', align: 'right', key: 'quota' },
        { label: '已报', width: '80px', align: 'right', key: 'signedCount' },
        { label: '剩余', width: '80px', align: 'right', key: 'remaining' },
        { label: '费用(元)', width: '100px', align: 'right', render: function (r) { return Number(r.fee || 0).toFixed(2); } },
        { label: '参赛资格', width: '110px', render: function (r) {
          const limit = Number(r.genderLimit || 0);
          return limit === 1 ? '限男生报名' : limit === 2 ? '限女生报名' : '不限性别';
        } },
        {
          label: '操作', width: '110px', align: 'center',
          render: function (r) {
            const title = r.disabled ? (r.hint || '不可选择') : (r.selected ? '取消选择' : '选择该组别');
            return '<label class="sl-group-check' + (r.disabled ? ' is-disabled' : '') + '" title="' + SL.esc(title) + '">' +
              '<input type="checkbox" data-pick="' + SL.esc(r.id) + '"' + (r.selected ? ' checked' : '') +
              (r.disabled ? ' disabled' : '') + ' aria-label="选择组别：' + SL.esc(r.name || '') + '" />' +
              '<span class="sl-group-check__box" aria-hidden="true"></span>' +
              (r.hint ? '<span class="sl-group-check__hint">' + SL.esc(r.hint) + '</span>' : '') +
              '</label>';
          }
        }
      ]
    });
    tableEl.classList.remove('sl-loading');
  }

  function renderSelected() {
    const selected = groups.find(function (g) { return Number(g.id) === Number(selectedGroupId); });
    if (selected) selectedEl.textContent = selected.name;
    else selectedEl.textContent = '请先在上方组别表中选择组别';
    submitBtn.disabled = !selectedGroupId || !canRegister();
  }

  function renderDetail() {
    if (!eventInfo) {
      bodyEl.hidden = true;
      emptyEl.hidden = false;
      titleEl.textContent = '赛事详情';
      return;
    }
    emptyEl.hidden = true;
    bodyEl.hidden = false;
    titleEl.textContent = eventInfo.name || '赛事详情';
    document.getElementById('d-type').textContent = SL.statusLabel('eventType', eventInfo.type);
    document.getElementById('d-status').textContent = SL.statusLabel('eventStatus', eventInfo.status);
    document.getElementById('d-location').textContent = eventInfo.location || '—';
    document.getElementById('d-date').textContent = eventInfo.eventDate || '—';
    document.getElementById('d-sign-start').textContent = SL.formatDateTime(eventInfo.signStart);
    document.getElementById('d-sign-end').textContent = SL.formatDateTime(eventInfo.signEnd);
    document.getElementById('d-desc').textContent = eventInfo.description || '暂无说明';
    const state = registrationState();
    alertEl.hidden = state.ok;
    if (!state.ok) {
      const span = alertEl.querySelector('span');
      if (span) span.textContent = state.message;
    }
    renderGroups();
    renderSelected();
  }

  async function loadDetail() {
    SL.setLoading(document.getElementById('event-detail-page'), true);
    try {
      const data = await SL.api.get('/events/' + eventId);
      eventInfo = (data && data.event) || data || null;
      groups = (data && data.groups) || (eventInfo && eventInfo.groups) || [];
      selectedGroupId = null;
      renderDetail();
    } catch (e) {
      eventInfo = null;
      groups = [];
      renderDetail();
    } finally {
      SL.setLoading(document.getElementById('event-detail-page'), false);
    }
  }

  tableEl.addEventListener('click', function (event) {
    const input = event.target.closest('input[data-pick]');
    if (!input || input.disabled) return;
    const id = input.getAttribute('data-pick');
    selectedGroupId = String(selectedGroupId) === String(id) ? null : id;
    renderGroups();
    renderSelected();
  });

  const validator = SL.bindForm(formEl, {
    emergencyName: [{ required: true, message: '请输入紧急联系人姓名' }],
    emergencyPhone: [
      { required: true, message: '请输入紧急联系人手机号' },
      { validator: function (v) { return SL.isPhone(v) ? '' : '手机号格式不正确'; } }
    ],
    clothesSize: [{ required: true, message: '请选择服装尺码' }],
    agree: [{ validator: function (v) { return v ? '' : '请阅读并同意《参赛免责声明》'; } }]
  }, submit);

  async function submit() {
    if (submitting) return;
    const state = registrationState();
    if (!state.ok) {
      SL.toast(state.message, 'warning');
      return;
    }
    if (!selectedGroupId) {
      SL.toast('请先选择报名组别', 'warning');
      return;
    }
    if (!validator.validate()) return;
    submitting = true;
    SL.setLoading(submitBtn, true);
    try {
      const data = await SL.api.post('/registrations', {
        eventId: Number(eventId),
        groupId: Number(selectedGroupId),
        emergencyName: String(SL.fieldValue(formEl, 'emergencyName')).trim(),
        emergencyPhone: String(SL.fieldValue(formEl, 'emergencyPhone')).trim(),
        clothesSize: SL.fieldValue(formEl, 'clothesSize')
      });
      const bibText = data && data.bibNo ? '，参赛号 ' + data.bibNo : '';
      SL.toast('报名已提交' + bibText + '，请等待审核', 'success');
      formEl.reset();
      formEl.querySelector('[name="clothesSize"]').value = 'M';
      selectedGroupId = null;
      await loadDetail();
    } catch (e) {
      /* 统一提示 */
    } finally {
      submitting = false;
      SL.setLoading(submitBtn, false);
    }
  }

  document.getElementById('btn-back').addEventListener('click', function () {
    history.back();
  });
  document.getElementById('btn-back-list').addEventListener('click', function () {
    location.href = SL.ctx() + '/events';
  });
  loadDetail();
})();
