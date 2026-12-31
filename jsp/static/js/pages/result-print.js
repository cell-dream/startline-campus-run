(function () {
  const SL = window.SL;
  const params = new URLSearchParams(location.search);
  const type = params.get('type') === 'awards' ? 'awards' : 'results';
  const eventId = params.get('eventId') || '';
  const itemId = params.get('itemId') || '';
  const tableEl = document.getElementById('print-table');
  const emptyEl = document.getElementById('print-empty');
  const sheetEl = document.getElementById('print-sheet');
  const titleEl = document.getElementById('sheet-title');
  const subEl = document.getElementById('sheet-sub');

  const columns = [
    { label: '名次', width: '80px', align: 'center', render: function (r, i) { return SL.esc(r.rank === null || r.rank === undefined ? i + 1 : r.rank); } },
    { label: '姓名', key: 'realName', width: '110px' },
    { label: '学号', key: 'studentNo', width: '120px' },
    { label: '成绩', width: '140px', align: 'right', render: function (r) { return SL.esc(r.scoreText !== null && r.scoreText !== undefined ? r.scoreText : r.score !== null && r.score !== undefined ? r.score : '—'); } },
    { label: '备注', key: 'remark' }
  ];

  function renderGroups(rows) {
    if (!rows.length) {
      tableEl.innerHTML = '';
      tableEl.classList.add('el-table', 'el-table--striped');
      SL.renderTable(tableEl, {
        loading: false,
        emptyText: '暂无公示数据',
        rows: [],
        columns: columns
      });
      return;
    }
    SL.setLoading(tableEl, false);
    tableEl.classList.remove('el-table', 'el-table--striped');
    const groups = SL.groupByItem(rows);
    tableEl.innerHTML = groups
      .map(function (group, gi) {
        return (
          '<section class="meet-item-group">' +
          '<div class="meet-item-group__head">' +
          '<h3 class="meet-item-group__title">' + SL.esc(group.itemName) + '</h3>' +
          '<span class="meet-item-group__meta">共 ' + group.rows.length + ' 条</span>' +
          '</div>' +
          '<div class="el-table el-table--striped" id="print-group-' + gi + '"></div>' +
          '</section>'
        );
      })
      .join('');
    groups.forEach(function (group, gi) {
      SL.renderTable(document.getElementById('print-group-' + gi), {
        loading: false,
        emptyText: '暂无公示数据',
        rows: group.rows,
        columns: columns
      });
    });
  }

  async function load() {
    titleEl.textContent = type === 'awards' ? '获奖名单公示' : '比赛成绩公示';
    document.getElementById('generated-at').textContent = SL.formatDateTime(new Date(), true);
    if (!eventId) {
      emptyEl.hidden = false;
      sheetEl.hidden = true;
      return;
    }
    emptyEl.hidden = true;
    sheetEl.hidden = false;
    document.getElementById('btn-print').disabled = false;
    const apiParams = { eventId: eventId };
    if (itemId) apiParams.itemId = itemId;
    const results = await Promise.all([
      SL.api.get('/events/' + eventId).catch(function () { return null; }),
      (type === 'awards' ? SL.api.get('/meet/results/awards', apiParams) : SL.api.get('/meet/results', apiParams)).catch(function () { return null; })
    ]);
    const detail = results[0];
    const info = (detail && detail.event) || detail || null;
    subEl.textContent = info && info.name ? 'StartLine · ' + info.name : 'StartLine 校园体育综合服务平台';
    renderGroups(SL.toList(results[1]));
  }

  document.getElementById('btn-back').addEventListener('click', function () {
    location.href = SL.ctx() + '/meet/publish';
  });
  document.getElementById('btn-go-publish').addEventListener('click', function () {
    location.href = SL.ctx() + '/meet/publish';
  });
  document.getElementById('btn-print').addEventListener('click', function () {
    window.print();
  });
  load();
})();
