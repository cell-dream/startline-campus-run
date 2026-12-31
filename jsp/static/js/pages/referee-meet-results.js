(function () {
  const SL = window.SL;
  const eventSel = document.getElementById('event-select');
  const itemSel = document.getElementById('item-select');
  const tableEl = document.getElementById('meet-result-table');
  let events = [];
  let items = [];
  let rows = [];
  let loading = false;

  function eventOptions() {
    const meetEvents = events.filter(function (e) { return Number(e.type) === 2; });
    return meetEvents.length ? meetEvents : events;
  }

  function render() {
    if (loading || !rows.length) {
      tableEl.classList.add('el-table', 'el-table--striped');
      SL.renderTable(tableEl, {
        loading: loading,
        emptyText: '暂无赛程与参赛安排',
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
          '<span class="meet-item-group__meta">' + group.rows.length + ' 人</span>' +
          '</div>' +
          '<div class="el-table el-table--striped" id="referee-meet-group-' + gi + '"></div>' +
          '</section>'
        );
      })
      .join('');
    const columns = [
      { label: '轮次', width: '80px', render: function (r) { return Number(r.round) === 1 ? '决赛' : '预赛'; } },
      { label: '组次', key: 'heat', width: '70px', align: 'center' },
      { label: '道次', key: 'lane', width: '70px', align: 'center' },
      { label: '运动员', key: 'realName', width: '100px' },
      { label: '场地', key: 'place', width: '110px' },
      { label: '比赛时间', width: '150px', render: function (r) { return SL.esc(SL.formatDateTime(r.startTime)); } },
      { label: '状态', width: '100px', render: function (r) { return SL.statusTag('resultStatus', r.resultStatus); } },
      {
        label: '操作', width: '100px', align: 'center',
        render: function (r) {
          return '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit="' + SL.esc(r.id) + '">录入</button>';
        }
      }
    ];
    groups.forEach(function (group, gi) {
      SL.renderTable(document.getElementById('referee-meet-group-' + gi), {
        loading: false,
        emptyText: '暂无赛程与参赛安排',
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
    } catch (e) {
      events = [];
    }
  }

  async function loadItems() {
    if (!eventSel.value) {
      items = [];
      itemSel.innerHTML = '<option value="">全部项目</option>';
      return;
    }
    try {
      items = SL.toList(await SL.api.get('/admin/meet/items', { eventId: eventSel.value }));
    } catch (e) {
      items = [];
    }
    itemSel.innerHTML =
      '<option value="">全部项目</option>' +
      items.map(function (item) { return '<option value="' + SL.esc(item.id) + '">' + SL.esc(item.name) + '</option>'; }).join('');
  }

  async function loadRows() {
    if (!eventSel.value) {
      rows = [];
      render();
      return;
    }
    loading = true;
    render();
    try {
      const params = { eventId: eventSel.value };
      if (itemSel.value) params.itemId = itemSel.value;
      rows = SL.toList(await SL.api.get('/admin/meet/schedule', params));
    } catch (e) {
      rows = [];
    } finally {
      loading = false;
      render();
    }
  }

  function parseRaw(text) {
    const raw = String(text === null || text === undefined ? '' : text).trim();
    if (!raw) return null;
    if (/^\d+(\.\d+)?$/.test(raw)) return Number(raw);
    const parsed = SL.parseRaceTime(raw);
    return parsed === null ? raw : parsed;
  }

  function openDialog(row) {
    const dlg = SL.openDialog({
      title: '录入运动会成绩',
      width: '500px',
      html:
        '<form class="el-form dialog-form" id="meet-result-form">' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">选手 / 项目</label><div class="el-form-item__content"><span>' + SL.esc((row.realName || '—') + ' · ' + (row.itemName || '—')) + '</span></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">原始成绩</label><div class="el-form-item__content"><div class="unit-convert-input"><div class="el-input"><input class="el-input__inner" name="rawScore" value="' + SL.esc(row.rawScore || row.score || '') + '" placeholder="径赛输入秒或 m\'ss&quot;；田赛输入原始数值" /></div><div class="unit-convert-input__hint" id="raw-hint"></div></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">成绩单位</label><div class="el-form-item__content"><div class="el-radio-group">' +
        '<label class="el-radio"><input type="radio" name="unit" value="auto" checked /><span>自动</span></label>' +
        '<label class="el-radio"><input type="radio" name="unit" value="s" /><span>秒</span></label>' +
        '<label class="el-radio"><input type="radio" name="unit" value="cm" /><span>厘米</span></label>' +
        '</div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">成绩状态</label><div class="el-form-item__content"><div class="el-radio-group">' +
        '<label class="el-radio"><input type="radio" name="status" value="1" checked /><span>完赛</span></label>' +
        '<label class="el-radio"><input type="radio" name="status" value="0" /><span>未完赛</span></label>' +
        '<label class="el-radio"><input type="radio" name="status" value="2" /><span>弃赛</span></label>' +
        '</div></div></div>' +
        '<div id="meet-result-info"></div>' +
        '</form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>关闭</button><button type="button" class="el-button el-button--primary" id="btn-save-meet-result">保存成绩</button>'
    });
    const formEl = dlg.body.querySelector('#meet-result-form');
    const rawInput = formEl.querySelector('[name="rawScore"]');
    const hint = dlg.body.querySelector('#raw-hint');
    rawInput.addEventListener('input', function () {
      const raw = rawInput.value.trim();
      const num = /^\d+(\.\d+)?$/.test(raw) ? Number(raw) : SL.parseRaceTime(raw);
      hint.textContent = num === null || num === undefined ? '' : '= ' + SL.formatRaceTime(num) + '（' + Number(num).toFixed(2) + ' 秒）';
    });

    dlg.footer.querySelector('#btn-save-meet-result').addEventListener('click', async function () {
      const rawText = rawInput.value.trim();
      if (!rawText) {
        SL.toast('请填写原始成绩', 'warning');
        return;
      }
      try {
        const data = await SL.api.post('/referee/meet/results', {
          arrangementId: row.id,
          rawScore: parseRaw(rawText),
          unit: SL.fieldValue(formEl, 'unit'),
          status: Number(SL.fieldValue(formEl, 'status') || 1)
        });
        const info = dlg.body.querySelector('#meet-result-info');
        info.innerHTML =
          '<div class="el-alert el-alert--success"><span>换算结果：' + SL.esc(data && data.converted !== undefined ? data.converted : '—') +
          '，名次：' + SL.esc(data && data.rank !== undefined ? data.rank : '—') +
          '，破纪录：' + (data && data.recordBroken ? '是' : '否') + '</span></div>';
        SL.toast('成绩已录入', 'success');
        await loadRows();
      } catch (e) { /* 统一提示 */ }
    });
  }

  tableEl.addEventListener('click', function (event) {
    const btn = event.target.closest('[data-edit]');
    if (!btn) return;
    const row = rows.find(function (r) { return String(r.id) === btn.getAttribute('data-edit'); });
    if (row) openDialog(row);
  });
  eventSel.addEventListener('change', async function () {
    itemSel.innerHTML = '<option value="">全部项目</option>';
    await loadItems();
    await loadRows();
  });
  itemSel.addEventListener('change', loadRows);
  document.getElementById('btn-refresh').addEventListener('click', loadRows);

  (async function init() {
    await loadEvents();
    if (eventSel.value) {
      await loadItems();
      await loadRows();
    } else {
      render();
    }
  })();
})();
