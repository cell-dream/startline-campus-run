(function () {
  const SL = window.SL;
  const myTable = document.getElementById('my-result-table');
  const boardTable = document.getElementById('board-table');
  const eventSelect = document.getElementById('board-event');
  const role = Number(window.STARTLINE && window.STARTLINE.user && window.STARTLINE.user.role);

  if (role === 1) document.getElementById('btn-export').hidden = false;

  const myColumns = [
    { label: '赛事', key: 'eventName' },
    { label: '组别', key: 'groupName' },
    { label: '芯片成绩', width: '110px', align: 'right', render: function (r) { return SL.esc(SL.formatRaceTime(r.chipTime)); } },
    { label: '枪声成绩', width: '110px', align: 'right', render: function (r) { return SL.esc(SL.formatRaceTime(r.gunTime)); } },
    { label: '配速', width: '100px', align: 'right', render: function (r) { return SL.esc(SL.formatPace(r.paceSeconds)); } },
    { label: '总排名', key: 'rankOverall', width: '90px', align: 'center' },
    { label: '组别排名', key: 'rankGroup', width: '90px', align: 'center' },
    { label: '状态', width: '90px', render: function (r) { return SL.statusTag('resultStatus', r.status); } },
    { label: '公示', width: '90px', render: function (r) { return SL.statusTag('published', r.published); } }
  ];

  const boardColumns = [
    { label: '总排名', width: '90px', align: 'center', render: function (r, i) { return SL.esc(r.rankOverall === null || r.rankOverall === undefined ? i + 1 : r.rankOverall); } },
    { label: '参赛号', key: 'bibNo', width: '100px' },
    { label: '姓名', key: 'realName', width: '110px' },
    { label: '组别', key: 'groupName' },
    { label: '芯片成绩', width: '120px', align: 'right', render: function (r) { return SL.esc(SL.formatRaceTime(r.chipTime)); } },
    { label: '枪声成绩', width: '120px', align: 'right', render: function (r) { return SL.esc(SL.formatRaceTime(r.gunTime)); } },
    { label: '配速', width: '100px', align: 'right', render: function (r) { return SL.esc(SL.formatPace(r.paceSeconds)); } },
    { label: '组别排名', width: '100px', align: 'center', render: function (r) { return SL.esc(r.rankGroup === null || r.rankGroup === undefined ? '—' : r.rankGroup); } }
  ];

  async function loadMy() {
    SL.renderTable(myTable, { columns: myColumns, rows: [], loading: true, emptyText: '暂无个人成绩' });
    try {
      const data = await SL.api.get('/results/my', {});
      SL.renderTable(myTable, { columns: myColumns, rows: SL.toList(data), emptyText: '暂无个人成绩' });
    } catch (e) {
      SL.renderTable(myTable, { columns: myColumns, rows: [], emptyText: '暂无个人成绩' });
    }
  }

  async function loadEvents() {
    try {
      const data = await SL.api.get('/events', { page: 1, size: 100 });
      const rows = SL.toList(data);
      eventSelect.innerHTML = rows
        .map(function (item) {
          return '<option value="' + SL.esc(item.id) + '">' + SL.esc(item.name) + '</option>';
        })
        .join('');
    } catch (e) {
      eventSelect.innerHTML = '';
    }
  }

  let boardLoaded = false;
  async function loadBoard() {
    if (!eventSelect.value) {
      SL.renderTable(boardTable, { columns: boardColumns, rows: [], emptyText: '暂无成绩数据' });
      return;
    }
    SL.renderTable(boardTable, { columns: boardColumns, rows: [], loading: true, emptyText: '暂无成绩数据' });
    try {
      const data = await SL.api.get('/results', { eventId: eventSelect.value });
      SL.renderTable(boardTable, { columns: boardColumns, rows: SL.toList(data), emptyText: '暂无成绩数据' });
      boardLoaded = true;
    } catch (e) {
      SL.renderTable(boardTable, { columns: boardColumns, rows: [], emptyText: '暂无成绩数据' });
    }
  }

  document.querySelectorAll('[data-tab]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      const name = btn.getAttribute('data-tab');
      document.querySelectorAll('[data-tab]').forEach(function (b) {
        b.classList.toggle('is-active', b === btn);
      });
      document.querySelectorAll('[data-pane]').forEach(function (pane) {
        pane.hidden = pane.getAttribute('data-pane') !== name;
      });
      if (name === 'board' && !boardLoaded) loadBoard();
    });
  });

  eventSelect.addEventListener('change', loadBoard);
  document.getElementById('btn-board-refresh').addEventListener('click', loadBoard);
  document.getElementById('btn-export').addEventListener('click', async function () {
    if (!eventSelect.value) {
      SL.toast('请先选择赛事', 'warning');
      return;
    }
    try {
      const resp = await SL.api.blob('/results/export', { eventId: eventSelect.value });
      SL.api.saveBlob(resp, '成绩榜.csv');
    } catch (e) {
      /* 统一提示 */
    }
  });

  (async function init() {
    await loadMy();
    await loadEvents();
    if (eventSelect.value) await loadBoard();
  })();
})();
