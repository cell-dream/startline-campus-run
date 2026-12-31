(function () {
  const SL = window.SL;
  const eventSel = document.getElementById('event-select');
  const itemSel = document.getElementById('item-select');
  const tableEl = document.getElementById('publish-table');
  let events = [];
  let items = [];
  let rows = [];
  let loading = false;
  let activeTab = 'results';

  const columns = [
    { label: '名次', width: '80px', align: 'center', render: function (r, i) { return SL.esc(r.rank === null || r.rank === undefined ? i + 1 : r.rank); } },
    { label: '姓名', key: 'realName', width: '110px' },
    { label: '学号', key: 'studentNo', width: '120px' },
    { label: '成绩', width: '140px', align: 'right', render: function (r) { return SL.esc(r.scoreText !== null && r.scoreText !== undefined ? r.scoreText : r.score !== null && r.score !== undefined ? r.score : '—'); } },
    { label: '备注', key: 'remark' }
  ];

  function eventOptions() {
    const meetEvents = events.filter(function (e) { return Number(e.type) === 2; });
    return meetEvents.length ? meetEvents : events;
  }

  function render() {
    if (loading || !rows.length) {
      tableEl.classList.add('el-table', 'el-table--striped');
      SL.renderTable(tableEl, {
        loading: loading,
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
        const meta = activeTab === 'awards'
          ? '获奖 ' + group.rows.length + ' 人'
          : '共 ' + group.rows.length + ' 条成绩';
        return (
          '<section class="meet-item-group">' +
          '<div class="meet-item-group__head">' +
          '<h3 class="meet-item-group__title">' + SL.esc(group.itemName) + '</h3>' +
          '<span class="meet-item-group__meta">' + meta + '</span>' +
          '</div>' +
          '<div class="el-table el-table--striped" id="publish-group-' + gi + '"></div>' +
          '</section>'
        );
      })
      .join('');
    groups.forEach(function (group, gi) {
      SL.renderTable(document.getElementById('publish-group-' + gi), {
        loading: false,
        emptyText: '暂无公示数据',
        rows: group.rows,
        columns: columns
      });
    });
  }

  async function loadEvents() {
    try {
      events = SL.toList(await SL.api.get('/events', { page: 1, size: 100 }));
      const opts = eventOptions();
      eventSel.innerHTML =
        '<option value="">选择运动会</option>' +
        opts.map(function (e) { return '<option value="' + SL.esc(e.id) + '">' + SL.esc(e.name) + '</option>'; }).join('');
      if (opts.length) eventSel.value = String(opts[0].id);
    } catch (e) { events = []; }
  }

  async function loadItems() {
    if (!eventSel.value) {
      items = [];
      itemSel.innerHTML = '<option value="">全部项目</option>';
      return;
    }
    try {
      items = SL.toList(await SL.api.get('/admin/meet/items', { eventId: eventSel.value }));
    } catch (e) { items = []; }
    itemSel.innerHTML =
      '<option value="">全部项目</option>' +
      items.map(function (item) { return '<option value="' + SL.esc(item.id) + '">' + SL.esc(item.name) + '</option>'; }).join('');
  }

  async function loadData() {
    if (!eventSel.value) {
      rows = [];
      render();
      return;
    }
    loading = true;
    render();
    try {
      if (activeTab === 'awards') {
        rows = SL.toList(await SL.api.get('/meet/results/awards', { eventId: eventSel.value }));
      } else {
        rows = SL.toList(await SL.api.get('/meet/results', SL.compactParams({ eventId: eventSel.value, itemId: itemSel.value })));
      }
    } catch (e) { rows = []; } finally {
      loading = false;
      render();
    }
  }

  document.querySelectorAll('[data-tab]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      activeTab = btn.getAttribute('data-tab');
      document.querySelectorAll('[data-tab]').forEach(function (b) { b.classList.toggle('is-active', b === btn); });
      itemSel.hidden = activeTab === 'awards';
      loadData();
    });
  });
  eventSel.addEventListener('change', async function () {
    itemSel.innerHTML = '<option value="">全部项目</option>';
    await loadItems();
    await loadData();
  });
  itemSel.addEventListener('change', loadData);
  document.getElementById('btn-print').addEventListener('click', function () { window.print(); });
  document.getElementById('btn-open-print').addEventListener('click', function () {
    if (!eventSel.value) {
      SL.toast('请先选择运动会', 'warning');
      return;
    }
    const params = SL.compactParams({ eventId: eventSel.value, itemId: itemSel.value, type: activeTab });
    location.href = SL.ctx() + '/meet/publish/print?' + new URLSearchParams(params).toString();
  });

  (async function init() {
    await loadEvents();
    await loadItems();
    await loadData();
  })();
})();
