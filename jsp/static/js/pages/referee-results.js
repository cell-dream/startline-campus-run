(function () {
  const SL = window.SL;
  const eventSel = document.getElementById('event-select');
  const tableEl = document.getElementById('result-table');
  let rows = [];
  let loading = false;

  function parseInput(value) {
    const raw = String(value === null || value === undefined ? '' : value).trim();
    if (!raw) return null;
    if (/^\d+(\.\d+)?$/.test(raw)) return Number(Number(raw).toFixed(2));
    const parsed = SL.parseRaceTime(raw);
    return parsed === null ? null : Number(parsed.toFixed(2));
  }

  function render() {
    SL.renderTable(tableEl, {
      loading: loading,
      emptyText: '暂无待录入成绩的报名',
      rows: rows,
      columns: [
        { label: '参赛号', key: 'bibNo', width: '100px' },
        { label: '姓名', key: 'realName', width: '110px' },
        { label: '组别', key: 'groupName' },
        { label: '枪声成绩', width: '110px', align: 'right', render: function (r) { return SL.esc(SL.formatRaceTime(r.gunTime)); } },
        { label: '芯片成绩', width: '110px', align: 'right', render: function (r) { return SL.esc(SL.formatRaceTime(r.chipTime)); } },
        { label: '配速', width: '100px', align: 'right', render: function (r) { return SL.esc(SL.formatPace(r.paceSeconds)); } },
        { label: '成绩状态', width: '100px', render: function (r) { return SL.statusTag('resultStatus', r.status); } },
        {
          label: '操作', width: '110px', align: 'center',
          render: function (r) {
            const text = r.chipTime === null || r.chipTime === undefined ? '录入' : '修改';
            return '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit="' + SL.esc(r.id || r.registrationId) + '">' + text + '</button>';
          }
        }
      ]
    });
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

  async function loadRows() {
    if (!eventSel.value) {
      rows = [];
      render();
      return;
    }
    loading = true;
    render();
    try {
      rows = SL.toList(await SL.api.get('/results', { eventId: eventSel.value }));
    } catch (e) {
      rows = [];
    } finally {
      loading = false;
      render();
    }
  }

  function unitInputHtml(name, value) {
    const val = value === null || value === undefined ? '' : SL.formatRaceTime(value);
    return (
      '<div class="unit-convert-input">' +
      '<div class="el-input"><input class="el-input__inner" name="' + name + '" value="' + SL.esc(val) + '" placeholder="输入秒（如 225.5）或 m\'ss&quot;（如 3\'45&quot;50）" /></div>' +
      '<div class="unit-convert-input__hint" data-hint="' + name + '"></div></div>'
    );
  }

  function bindUnitHint(root, name, onChange) {
    const input = root.querySelector('[name="' + name + '"]');
    const hint = root.querySelector('[data-hint="' + name + '"]');
    function update() {
      const seconds = parseInput(input.value);
      if (seconds === null) hint.textContent = '';
      else hint.textContent = '= ' + SL.formatRaceTime(seconds) + '（' + seconds.toFixed(2) + ' 秒）';
      onChange(seconds);
    }
    input.addEventListener('input', update);
    update();
  }

  function openDialog(row) {
    const status = row.status === null || row.status === undefined ? SL.RESULT_STATUS.FINISHED : Number(row.status);
    const dlg = SL.openDialog({
      title: '录入路跑成绩',
      width: '480px',
      html:
        '<form class="el-form dialog-form" id="result-form">' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">选手</label><div class="el-form-item__content"><span>' + SL.esc((row.realName || '') + '（' + (row.bibNo || '') + '）') + '</span></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">枪声成绩</label><div class="el-form-item__content">' + unitInputHtml('gunTime', row.gunTime) + '</div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">芯片成绩</label><div class="el-form-item__content">' + unitInputHtml('chipTime', row.chipTime) + '</div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">成绩状态</label><div class="el-form-item__content"><div class="el-radio-group">' +
        '<label class="el-radio"><input type="radio" name="status" value="1"' + (status === 1 ? ' checked' : '') + ' /><span>完赛</span></label>' +
        '<label class="el-radio"><input type="radio" name="status" value="0"' + (status === 0 ? ' checked' : '') + ' /><span>未完赛</span></label>' +
        '<label class="el-radio"><input type="radio" name="status" value="2"' + (status === 2 ? ' checked' : '') + ' /><span>弃赛</span></label>' +
        '</div></div></div></form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--primary" id="btn-save-result">保存</button>'
    });
    const formEl = dlg.body.querySelector('#result-form');
    const values = {
      gunTime: row.gunTime === null || row.gunTime === undefined ? null : Number(row.gunTime),
      chipTime: row.chipTime === null || row.chipTime === undefined ? null : Number(row.chipTime)
    };
    bindUnitHint(formEl, 'gunTime', function (v) { values.gunTime = v; });
    bindUnitHint(formEl, 'chipTime', function (v) { values.chipTime = v; });
    dlg.footer.querySelector('#btn-save-result').addEventListener('click', async function () {
      const statusVal = Number(SL.fieldValue(formEl, 'status') || 1);
      if (statusVal === SL.RESULT_STATUS.FINISHED && (values.chipTime === null || values.chipTime === '')) {
        SL.toast('完赛必须填写芯片成绩', 'warning');
        return;
      }
      const registrationId = row.registrationId;
      if (!registrationId) {
        SL.toast('缺少报名记录 ID，无法保存成绩', 'error');
        return;
      }
      try {
        await SL.api.post('/referee/results', {
          registrationId: registrationId,
          gunTime: values.gunTime,
          chipTime: values.chipTime,
          status: statusVal
        });
        SL.toast('成绩已保存', 'success');
        dlg.close();
        await loadRows();
      } catch (e) { /* 统一提示 */ }
    });
  }

  tableEl.addEventListener('click', function (event) {
    const btn = event.target.closest('[data-edit]');
    if (!btn) return;
    const id = btn.getAttribute('data-edit');
    const row = rows.find(function (r) { return String(r.id || r.registrationId) === id || String(r.registrationId) === id; });
    if (row) openDialog(row);
  });
  eventSel.addEventListener('change', loadRows);
  document.getElementById('btn-refresh').addEventListener('click', loadRows);

  (async function init() {
    await loadEvents();
    if (eventSel.value) await loadRows();
    else render();
  })();
})();
