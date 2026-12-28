(function () {
  const SL = window.SL;
  const eventSel = document.getElementById('event-select');
  const itemSel = document.getElementById('item-select');
  const tableEl = document.getElementById('advancement-table');
  const topNInput = document.getElementById('top-n');
  let events = [];
  let items = [];
  let list = [];
  let loading = false;
  let generating = false;

  function eventOptions() {
    const meetEvents = events.filter(function (e) { return Number(e.type) === 2; });
    return meetEvents.length ? meetEvents : events;
  }
  function sourceText(row) {
    return Number(row.source) === 1 ? 'Excel 导入' : '规则生成';
  }

  function render() {
    SL.renderTable(tableEl, {
      loading: loading,
      emptyText: '暂无晋级名单',
      rows: list,
      columns: [
        { label: '姓名', key: 'realName', width: '110px' },
        { label: '学号', key: 'studentNo', width: '120px' },
        { label: '来源组次', key: 'fromHeat', width: '100px', align: 'center' },
        { label: '预赛名次', key: 'rank', width: '100px', align: 'center' },
        { label: '成绩', key: 'score', width: '120px' },
        { label: '来源', width: '120px', render: function (r) { return SL.esc(sourceText(r)); } }
      ]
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
      itemSel.innerHTML = '<option value="">选择比赛项目</option>';
      return;
    }
    try {
      items = SL.toList(await SL.api.get('/admin/meet/items', { eventId: eventSel.value }));
    } catch (e) { items = []; }
    itemSel.innerHTML =
      '<option value="">选择比赛项目</option>' +
      items.map(function (item) { return '<option value="' + SL.esc(item.id) + '">' + SL.esc(item.name) + '</option>'; }).join('');
    if (items.length) itemSel.value = String(items[0].id);
  }

  async function loadAdvancements() {
    if (!eventSel.value || !itemSel.value) {
      list = [];
      render();
      return;
    }
    loading = true;
    render();
    try {
      list = SL.toList(await SL.api.get('/admin/meet/advancements', { eventId: eventSel.value, itemId: itemSel.value }));
    } catch (e) { list = []; } finally {
      loading = false;
      render();
    }
  }

  async function handleGenerate() {
    if (!eventSel.value || !itemSel.value) {
      SL.toast('请先选择运动会与比赛项目', 'warning');
      return;
    }
    if (generating) return;
    generating = true;
    try {
      await SL.api.post('/admin/meet/advancements/generate', {
        eventId: Number(eventSel.value),
        itemId: Number(itemSel.value),
        topN: Number(SL.pickValue({ v: topNInput.value }, ['v']) || 2),
        byBestScore: true
      });
      SL.toast('晋级名单已按规则生成', 'success');
      await loadAdvancements();
    } catch (e) { /* 统一提示 */ } finally {
      generating = false;
    }
  }

  function openImport() {
    SL.openImportDialog({
      title: '导入晋级名单',
      tip: '导入将覆盖当前项目已有的晋级名单并留痕，仅支持 .xlsx ≤ 5MB',
      submitImport: async function (file) {
        if (!eventSel.value || !itemSel.value) {
          SL.toast('请先选择运动会与比赛项目', 'warning');
          throw new Error('缺少赛事或项目');
        }
        const fd = new FormData();
        fd.append('file', file);
        fd.append('eventId', String(eventSel.value));
        fd.append('itemId', String(itemSel.value));
        const data = await SL.api.post('/admin/meet/advancements/import', fd);
        await loadAdvancements();
        return data;
      }
    });
  }

  eventSel.addEventListener('change', async function () {
    await loadItems();
    await loadAdvancements();
  });
  itemSel.addEventListener('change', loadAdvancements);
  topNInput.addEventListener('input', function () {
    document.getElementById('btn-generate').textContent = '生成（前 ' + topNInput.value + ' 名 + 最好成绩）';
  });
  document.getElementById('btn-generate').addEventListener('click', handleGenerate);
  document.getElementById('btn-generate-top').addEventListener('click', handleGenerate);
  document.getElementById('btn-import').addEventListener('click', openImport);

  (async function init() {
    await loadEvents();
    await loadItems();
    await loadAdvancements();
  })();
})();
