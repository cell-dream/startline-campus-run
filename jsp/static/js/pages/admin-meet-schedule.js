(function () {
  const SL = window.SL;
  const eventSel = document.getElementById('event-select');
  const tableEl = document.getElementById('schedule-table');
  const conflictAlert = document.getElementById('conflict-alert');
  let events = [];
  let items = [];
  let rows = [];
  let loading = false;
  let generating = false;
  let saving = false;

  function eventOptions() {
    const meetEvents = events.filter(function (e) { return Number(e.type) === 2; });
    return meetEvents.length ? meetEvents : events;
  }

  function itemNameOf(itemId) {
    const matched = items.find(function (item) { return Number(item.id) === Number(itemId); });
    return matched ? matched.name : '';
  }

  function enrichRows(list) {
    return list.map(function (row) {
      return Object.assign({}, row, { itemName: row.itemName || itemNameOf(row.itemId) || '—' });
    });
  }

  function render() {
    if (loading || !rows.length) {
      tableEl.classList.add('el-table', 'el-table--striped');
      SL.renderTable(tableEl, {
        loading: loading,
        emptyText: '暂无赛程，请先自动编排',
        rows: [],
        columns: []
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
          '<span class="meet-item-group__meta">' + group.rows.length + ' 条赛程</span>' +
          '</div>' +
          '<div class="el-table el-table--striped" id="schedule-group-' + gi + '"></div>' +
          '</section>'
        );
      })
      .join('');
    const columns = [
      { label: '轮次', width: '90px', render: function (r) { return Number(r.round) === 1 ? '决赛' : '预赛'; } },
      { label: '组次', width: '130px', render: function (r) { return '<input class="el-input__inner el-input--small" type="number" min="1" data-idx="' + r._rowIndex + '" data-field="heat" value="' + SL.esc(r.heat === null || r.heat === undefined ? '' : r.heat) + '" style="width:110px" />'; } },
      { label: '道次', width: '130px', render: function (r) { return '<input class="el-input__inner el-input--small" type="number" min="1" data-idx="' + r._rowIndex + '" data-field="lane" value="' + SL.esc(r.lane === null || r.lane === undefined ? '' : r.lane) + '" style="width:110px" />'; } },
      { label: '场地', width: '170px', render: function (r) { return '<input class="el-input__inner el-input--small" data-idx="' + r._rowIndex + '" data-field="place" value="' + SL.esc(r.place || '') + '" style="width:150px" />'; } },
      { label: '比赛时间', width: '230px', render: function (r) { return '<input class="el-input__inner el-input--small" type="datetime-local" step="1" data-idx="' + r._rowIndex + '" data-field="startTime" value="' + SL.esc(String(r.startTime || '').replace(' ', 'T').slice(0, 19)) + '" style="width:220px" />'; } }
    ];
    groups.forEach(function (group, gi) {
      const host = document.getElementById('schedule-group-' + gi);
      const groupRows = group.rows.map(function (row) {
        return Object.assign({}, row, { _rowIndex: rows.indexOf(row) });
      });
      SL.renderTable(host, {
        loading: false,
        emptyText: '暂无赛程',
        rows: groupRows,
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
    } catch (e) {
      events = [];
    }
  }

  async function loadItems() {
    if (!eventSel.value) {
      items = [];
      return;
    }
    try {
      items = SL.toList(await SL.api.get('/admin/meet/items', { eventId: eventSel.value }));
    } catch (e) {
      items = [];
    }
  }

  async function loadSchedule() {
    if (!eventSel.value) {
      rows = [];
      render();
      return;
    }
    loading = true;
    render();
    try {
      rows = enrichRows(SL.toList(await SL.api.get('/admin/meet/schedule', { eventId: eventSel.value })));
    } catch (e) {
      rows = [];
    } finally {
      loading = false;
      render();
    }
  }

  async function handleGenerate() {
    if (!eventSel.value) {
      SL.toast('请先选择运动会', 'warning');
      return;
    }
    if (generating) return;
    generating = true;
    conflictAlert.hidden = true;
    try {
      const data = await SL.api.post('/admin/meet/schedule/generate', { eventId: Number(eventSel.value) });
      const schedules = data && Array.isArray(data.schedules) ? data.schedules : [];
      if (schedules.length) {
        rows = enrichRows(schedules);
        render();
      } else {
        await loadSchedule();
      }
      SL.toast('自动编排完成，可继续手工调整', 'success');
    } catch (e) { /* 统一提示 */ } finally {
      generating = false;
    }
  }

  async function handleSave() {
    if (!eventSel.value) return;
    if (saving) return;
    saving = true;
    conflictAlert.hidden = true;
    try {
      const schedules = rows.map(function (row) {
        return {
          id: row.id,
          itemId: row.itemId,
          round: row.round,
          heat: Number(row.heat),
          lane: Number(row.lane),
          place: row.place,
          startTime: row.startTime,
          userId: row.userId
        };
      });
      await SL.api.post('/admin/meet/schedule/save', { eventId: Number(eventSel.value), schedules: schedules });
      SL.toast('赛程调整已保存', 'success');
      await loadSchedule();
    } catch (e) {
      conflictAlert.hidden = false;
      conflictAlert.querySelector('span').textContent = '保存失败：' + ((e && e.message) || '存在赛程冲突，请检查场地、时间与人员安排');
    } finally {
      saving = false;
    }
  }

  async function openOrderbook() {
    if (!eventSel.value) {
      SL.toast('请先选择运动会', 'warning');
      return;
    }
    let orderRows = [];
    const dlg = SL.openDialog({
      title: '秩序册预览',
      width: '880px',
      html: '<div class="el-table el-table--striped" id="orderbook-table"></div>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>关闭</button><button type="button" class="el-button el-button--primary" id="btn-print-orderbook">打印</button>'
    });
    const box = dlg.body.querySelector('#orderbook-table');
    SL.setLoading(box, true);
    try {
      const data = await SL.api.get('/admin/meet/orderbook', { eventId: eventSel.value });
      if (data && Array.isArray(data.schedules)) orderRows = data.schedules;
      else if (data && Array.isArray(data.list)) orderRows = data.list;
      else if (Array.isArray(data)) orderRows = data;
    } catch (e) {
      orderRows = [];
    }
    SL.setLoading(box, false);
    SL.renderTable(box, {
      emptyText: '暂无秩序册数据',
      rows: orderRows,
      columns: [
        { label: '时间', width: '160px', render: function (r) { return SL.esc(SL.formatDateTime(r.startTime)); } },
        { label: '项目', key: 'itemName' },
        { label: '轮次', width: '80px', render: function (r) { return Number(r.round) === 1 ? '决赛' : '预赛'; } },
        { label: '组次', key: 'heat', width: '70px', align: 'center' },
        { label: '道次', key: 'lane', width: '70px', align: 'center' },
        { label: '场地', key: 'place', width: '120px' },
        { label: '运动员', key: 'realName', width: '100px' }
      ]
    });
    dlg.footer.querySelector('#btn-print-orderbook').addEventListener('click', function () { window.print(); });
  }

  tableEl.addEventListener('change', function (event) {
    const input = event.target.closest('[data-idx][data-field]');
    if (!input) return;
    const idx = Number(input.getAttribute('data-idx'));
    const field = input.getAttribute('data-field');
    if (!rows[idx]) return;
    rows[idx][field] = field === 'heat' || field === 'lane' ? Number(input.value) : input.value;
  });

  eventSel.addEventListener('change', async function () {
    await loadItems();
    await loadSchedule();
  });
  document.getElementById('btn-generate').addEventListener('click', handleGenerate);
  document.getElementById('btn-save').addEventListener('click', handleSave);
  document.getElementById('btn-orderbook').addEventListener('click', openOrderbook);

  (async function init() {
    await loadEvents();
    await loadItems();
    await loadSchedule();
  })();
})();
