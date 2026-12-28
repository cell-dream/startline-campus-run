(function () {
  const SL = window.SL;
  const tableEl = document.getElementById('task-table');
  const pagerEl = document.getElementById('task-pager');
  let listCtrl = null;

  function distanceRange(row) {
    const min = row.minDistanceM !== undefined && row.minDistanceM !== null ? row.minDistanceM : row.minDistance;
    const max = row.maxDistanceM !== undefined && row.maxDistanceM !== null ? row.maxDistanceM : row.maxDistance;
    if (min === null || min === undefined || max === null || max === undefined) return '—';
    return min + ' ~ ' + max + ' 米';
  }

  function paceRange(row) {
    const min = row.paceMinS !== undefined && row.paceMinS !== null ? row.paceMinS : row.paceMin;
    const max = row.paceMaxS !== undefined && row.paceMaxS !== null ? row.paceMaxS : row.paceMax;
    if (min === null || min === undefined || max === null || max === undefined) return '—';
    return SL.formatPace(min) + ' ~ ' + SL.formatPace(max);
  }

  function openEditor(row) {
    const form = Object.assign(
      { id: null, term: '', startDate: '', endDate: '', requiredTimes: 10, minDistanceM: 2000, maxDistanceM: 5000, paceMinS: 180, paceMaxS: 600, status: 1 },
      row || {}
    );
    const num = function (name, value, step, extra) {
      return (
        '<div class="el-input-number" data-step="' + step + '"><button type="button" class="el-input-number__decrease">-</button>' +
        '<input type="number" name="' + name + '" value="' + SL.esc(value) + '" ' + (extra || '') + ' />' +
        '<button type="button" class="el-input-number__increase">+</button></div>'
      );
    };
    const dlg = SL.openDialog({
      title: form.id ? '编辑任务' : '新增任务',
      width: '560px',
      html:
        '<form class="el-form dialog-form" id="task-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:120px">学期</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="term" placeholder="如 2026-2027-1" value="' + SL.esc(form.term) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:120px">有效开始</label><div class="el-form-item__content"><input class="el-input__inner" type="date" name="startDate" value="' + SL.esc(form.startDate) + '" /></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:120px">有效结束</label><div class="el-form-item__content"><input class="el-input__inner" type="date" name="endDate" value="' + SL.esc(form.endDate) + '" /></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:120px">要求次数</label><div class="el-form-item__content">' + num('requiredTimes', form.requiredTimes, 1, 'min="1" max="200"') + '</div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:120px">单次里程下限(米)</label><div class="el-form-item__content">' + num('minDistanceM', form.minDistanceM, 500, 'min="0"') + '</div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:120px">单次里程上限(米)</label><div class="el-form-item__content">' + num('maxDistanceM', form.maxDistanceM, 500, 'min="0"') + '</div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:120px">配速下限(秒/km)</label><div class="el-form-item__content">' + num('paceMinS', form.paceMinS, 10, 'min="0"') + '</div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:120px">配速上限(秒/km)</label><div class="el-form-item__content">' + num('paceMaxS', form.paceMaxS, 10, 'min="0"') + '</div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:120px">启用状态</label><div class="el-form-item__content"><label class="el-switch"><input type="checkbox" name="status"' + (Number(form.status) === 1 ? ' checked' : '') + ' /><span class="el-switch__core"></span></label></div></div>' +
        '</form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--primary" id="btn-save-task">保存</button>'
    });
    const formEl = dlg.body.querySelector('#task-form');
    const validator = SL.bindForm(formEl, {
      term: [
        { required: true, message: '请输入学期（如 2026-2027-1）' },
        { pattern: /^\d{4}-\d{4}-[12]$/, message: '学期格式：2026-2027-1' }
      ],
      startDate: [{ required: true, message: '请选择有效开始日期' }],
      endDate: [{ required: true, message: '请选择有效结束日期' }],
      requiredTimes: [{ required: true, message: '请输入要求次数' }]
    });
    dlg.footer.querySelector('#btn-save-task').addEventListener('click', async function () {
      if (!validator.validate()) return;
      try {
        await SL.api.post('/admin/run/tasks/save', {
          id: form.id,
          term: SL.fieldValue(formEl, 'term'),
          startDate: SL.fieldValue(formEl, 'startDate'),
          endDate: SL.fieldValue(formEl, 'endDate'),
          requiredTimes: Number(SL.fieldValue(formEl, 'requiredTimes') || 0),
          minDistanceM: Number(SL.fieldValue(formEl, 'minDistanceM') || 0),
          maxDistanceM: Number(SL.fieldValue(formEl, 'maxDistanceM') || 0),
          paceMinS: Number(SL.fieldValue(formEl, 'paceMinS') || 0),
          paceMaxS: Number(SL.fieldValue(formEl, 'paceMaxS') || 0),
          status: formEl.querySelector('[name="status"]').checked ? 1 : 0
        });
        SL.toast(form.id ? '任务已更新' : '任务已创建', 'success');
        dlg.close();
        await listCtrl.load();
      } catch (e) { /* 统一提示 */ }
    });
  }

  listCtrl = SL.createList({
    initialQuery: { keyword: '' },
    fetcher: function (params) {
      return SL.api.get('/admin/run/tasks', SL.compactParams(params));
    },
    tableEl: tableEl,
    pagerEl: pagerEl,
    emptyText: '暂无跑步任务',
    columns: [
      { label: '学期', render: function (r) { return SL.esc(SL.formatTerm(r.term)); } },
      { label: '有效日期', width: '200px', render: function (r) { return SL.esc((r.startDate || '—') + ' ~ ' + (r.endDate || '—')); } },
      { label: '要求次数', width: '100px', align: 'right', render: function (r) { return r.requiredTimes === null || r.requiredTimes === undefined ? '—' : SL.esc(r.requiredTimes); } },
      { label: '单次里程要求', render: function (r) { return SL.esc(distanceRange(r)); } },
      { label: '配速阈值', width: '160px', render: function (r) { return SL.esc(paceRange(r)); } },
      { label: '状态', width: '90px', render: function (r) { return SL.statusTag('taskStatus', r.status); } },
      {
        label: '操作', width: '170px', align: 'center',
        render: function (r) {
          const enabled = Number(r.status) === 1;
          return (
            '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit="' + SL.esc(r.id) + '">编辑</button>' +
            '<button type="button" class="el-button el-button--' + (enabled ? 'danger' : 'success') + ' el-button--small is-plain" data-toggle="' + SL.esc(r.id) + '">' + (enabled ? '停用' : '启用') + '</button>'
          );
        }
      }
    ]
  });

  tableEl.addEventListener('click', function (event) {
    const editBtn = event.target.closest('[data-edit]');
    if (editBtn) {
      const row = listCtrl.state.rows.find(function (r) { return String(r.id) === editBtn.getAttribute('data-edit'); });
      if (row) openEditor(row);
      return;
    }
    const toggleBtn = event.target.closest('[data-toggle]');
    if (toggleBtn) {
      const row = listCtrl.state.rows.find(function (r) { return String(r.id) === toggleBtn.getAttribute('data-toggle'); });
      if (!row) return;
      const enabled = Number(row.status) === 1;
      SL.confirmAction(enabled ? '确定停用该任务吗？' : '确定启用该任务吗？', async function () {
        await SL.api.post('/admin/run/tasks/status', { id: row.id, status: enabled ? 0 : 1 });
        SL.toast(enabled ? '任务已停用' : '任务已启用', 'success');
        await listCtrl.load();
      });
    }
  });

  document.getElementById('btn-create').addEventListener('click', function () { openEditor(null); });
  document.getElementById('btn-search').addEventListener('click', function () {
    listCtrl.state.query.keyword = document.getElementById('q-keyword').value.trim();
    listCtrl.search();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    document.getElementById('q-keyword').value = '';
    listCtrl.state.query.keyword = '';
    listCtrl.reset();
  });
  document.getElementById('q-keyword').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') document.getElementById('btn-search').click();
  });
})();
