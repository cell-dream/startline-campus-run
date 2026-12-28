(function () {
  const SL = window.SL;
  const eventSel = document.getElementById('event-select');
  const keywordEl = document.getElementById('checkin-keyword');
  const tableEl = document.getElementById('checkin-table');
  const checkedEl = document.getElementById('checked-count');
  const totalEl = document.getElementById('total-count');
  let rows = [];
  let loading = false;

  function render() {
    SL.renderTable(tableEl, {
      loading: loading,
      emptyText: '暂无签到名单',
      rows: rows,
      columns: [
        { label: '学号', key: 'studentNo', width: '120px' },
        { label: '姓名', key: 'realName', width: '110px' },
        { label: '组别', key: 'groupName' },
        { label: '参赛号', key: 'bibNo', width: '100px' },
        { label: '报名状态', width: '110px', render: function (r) { return SL.statusTag('registrationStatus', r.registrationStatus !== undefined && r.registrationStatus !== null ? r.registrationStatus : r.regStatus); } },
        { label: '签到状态', width: '110px', render: function (r) { return SL.statusTag('checkinStatus', r.checkinStatus !== undefined && r.checkinStatus !== null ? r.checkinStatus : r.status); } },
        { label: '签到时间', width: '150px', render: function (r) { return SL.esc(SL.formatDateTime(r.checkinTime)); } }
      ]
    });
    checkedEl.textContent = rows.filter(function (item) {
      return Number(item.checkinStatus !== undefined && item.checkinStatus !== null ? item.checkinStatus : item.status) === 1;
    }).length;
    totalEl.textContent = rows.length;
  }

  async function loadEvents() {
    try {
      const data = await SL.api.get('/events', { page: 1, size: 100, type: SL.EVENT_TYPE.ROAD_RACE, status: 1 });
      const list = SL.toList(data);
      eventSel.innerHTML =
        '<option value="">选择赛事</option>' +
        list.map(function (item) { return '<option value="' + SL.esc(item.id) + '">' + SL.esc(item.name) + '</option>'; }).join('');
      if (list.length > 0) eventSel.value = String(list[0].id);
    } catch (e) {
      eventSel.innerHTML = '<option value="">选择赛事</option>';
    }
  }

  async function loadList() {
    if (!eventSel.value) {
      rows = [];
      render();
      return;
    }
    loading = true;
    render();
    try {
      rows = SL.toList(await SL.api.get('/referee/checkins', SL.compactParams({ eventId: eventSel.value, keyword: keywordEl.value.trim() })));
    } catch (e) {
      rows = [];
    } finally {
      loading = false;
      render();
    }
  }

  async function handleCheckin() {
    if (!eventSel.value) {
      SL.toast('请先选择赛事', 'warning');
      return;
    }
    const value = keywordEl.value.trim();
    if (!value) {
      SL.toast('请输入参赛号或学号', 'warning');
      return;
    }
    try {
      const data = await SL.api.post('/referee/checkin', { eventId: Number(eventSel.value), keyword: value });
      const nameText = data && data.realName ? data.realName + (data.bibNo ? '（' + data.bibNo + '）' : '') : (data && data.bibNo) || value;
      SL.toast('签到核销成功：' + nameText, 'success');
      keywordEl.value = '';
      keywordEl.focus();
      await loadList();
    } catch (e) {
      /* 统一提示 */
    }
  }

  eventSel.addEventListener('change', loadList);
  keywordEl.addEventListener('keyup', function (event) {
    if (event.key === 'Enter') handleCheckin();
  });
  document.getElementById('btn-checkin').addEventListener('click', handleCheckin);
  document.getElementById('btn-refresh').addEventListener('click', loadList);

  (async function init() {
    await loadEvents();
    if (eventSel.value) await loadList();
    else render();
  })();
})();
