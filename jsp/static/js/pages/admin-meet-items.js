(function () {
  const SL = window.SL;
  const eventSel = document.getElementById('event-select');
  const tableEl = document.getElementById('meet-item-table');
  let events = [];
  let items = [];
  let loading = false;

  function eventOptions() {
    const meetEvents = events.filter(function (e) { return Number(e.type) === 2; });
    return meetEvents.length ? meetEvents : events;
  }

  function render() {
    SL.renderTable(tableEl, {
      loading: loading,
      emptyText: '暂无比赛项目',
      rows: items,
      columns: [
        { label: '项目名称', key: 'name' },
        { label: '类型', width: '90px', render: function (r) { return SL.statusTag('meetItemType', r.type); } },
        { label: '距离 / 器材', render: function (r) { return SL.esc(r.distanceOrSpec || '—'); } },
        { label: '组别范围', width: '110px', render: function (r) { return SL.esc(r.genderScope || '—'); } },
        { label: '晋级名额', width: '100px', align: 'center', render: function (r) { return SL.esc(r.topN === null || r.topN === undefined ? '—' : r.topN); } },
        { label: '最好成绩补位', width: '130px', align: 'center', render: function (r) { return Number(r.byBestScore) === 1 ? '是' : '否'; } },
        {
          label: '操作', width: '170px', align: 'center',
          render: function (r) {
            return (
              '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit="' + SL.esc(r.id) + '">编辑</button>' +
              '<button type="button" class="el-button el-button--danger el-button--small is-plain" data-delete="' + SL.esc(r.id) + '">删除</button>'
            );
          }
        }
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
    } catch (e) {
      events = [];
    }
  }

  async function loadItems() {
    if (!eventSel.value) {
      items = [];
      render();
      return;
    }
    loading = true;
    render();
    try {
      items = SL.toList(await SL.api.get('/admin/meet/items', { eventId: eventSel.value }));
    } catch (e) {
      items = [];
    } finally {
      loading = false;
      render();
    }
  }

  function openEditor(row) {
    const form = Object.assign({ id: null, name: '', type: 0, distanceOrSpec: '', genderScope: '', topN: 2, byBestScore: 1 }, row || {});
    const dlg = SL.openDialog({
      title: form.id ? '编辑项目' : '新增项目',
      width: '520px',
      html:
        '<form class="el-form dialog-form" id="meet-item-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:110px">项目名称</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="name" placeholder="如：男子 100 米" value="' + SL.esc(form.name) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:110px">项目类型</label><div class="el-form-item__content"><div class="el-radio-group">' +
        '<label class="el-radio"><input type="radio" name="type" value="0"' + (Number(form.type) !== 1 ? ' checked' : '') + ' /><span>径赛</span></label>' +
        '<label class="el-radio"><input type="radio" name="type" value="1"' + (Number(form.type) === 1 ? ' checked' : '') + ' /><span>田赛</span></label>' +
        '</div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:110px" id="spec-label">' + (Number(form.type) === 0 ? '距离(米)' : '器材规格') + '</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="distanceOrSpec" placeholder="如 100 / 跳高架 / 铅球 5kg" value="' + SL.esc(form.distanceOrSpec || '') + '" /></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:110px">组别范围</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="genderScope" placeholder="如：男子组 / 女子组 / 不限" value="' + SL.esc(form.genderScope || '') + '" /></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:110px">晋级名额</label><div class="el-form-item__content"><div class="el-input-number" data-step="1"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="topN" min="1" max="20" value="' + SL.esc(form.topN) + '" /><button type="button" class="el-input-number__increase">+</button></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:110px">最好成绩补位</label><div class="el-form-item__content"><label class="el-switch"><input type="checkbox" name="byBestScore"' + (Number(form.byBestScore) === 1 ? ' checked' : '') + ' /><span class="el-switch__core"></span></label></div></div>' +
        '</form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--primary" id="btn-save-meet-item">保存</button>'
    });
    const formEl = dlg.body.querySelector('#meet-item-form');
    const specLabel = dlg.body.querySelector('#spec-label');
    formEl.querySelectorAll('[name="type"]').forEach(function (radio) {
      radio.addEventListener('change', function () {
        specLabel.textContent = Number(SL.fieldValue(formEl, 'type')) === 0 ? '距离(米)' : '器材规格';
      });
    });
    const validator = SL.bindForm(formEl, {
      name: [{ required: true, message: '请输入项目名称' }],
      type: [{ required: true, message: '请选择项目类型' }]
    });
    dlg.footer.querySelector('#btn-save-meet-item').addEventListener('click', async function () {
      if (!validator.validate()) return;
      try {
        await SL.api.post('/admin/meet/items/save', {
          id: form.id,
          eventId: Number(eventSel.value),
          name: SL.fieldValue(formEl, 'name'),
          type: Number(SL.fieldValue(formEl, 'type') || 0),
          distanceOrSpec: SL.fieldValue(formEl, 'distanceOrSpec'),
          genderScope: SL.fieldValue(formEl, 'genderScope'),
          topN: Number(SL.fieldValue(formEl, 'topN') || 2),
          byBestScore: formEl.querySelector('[name="byBestScore"]').checked ? 1 : 0
        });
        SL.toast(form.id ? '项目已更新' : '项目已创建', 'success');
        dlg.close();
        await loadItems();
      } catch (e) { /* 统一提示 */ }
    });
  }

  tableEl.addEventListener('click', function (event) {
    const editBtn = event.target.closest('[data-edit]');
    if (editBtn) {
      const row = items.find(function (r) { return String(r.id) === editBtn.getAttribute('data-edit'); });
      if (row) openEditor(row);
      return;
    }
    const delBtn = event.target.closest('[data-delete]');
    if (delBtn) {
      const row = items.find(function (r) { return String(r.id) === delBtn.getAttribute('data-delete'); });
      if (!row) return;
      SL.confirmAction('确定删除该项目吗？已有赛程时后端将拒绝删除。', async function () {
        await SL.api.post('/admin/meet/items/delete', { id: row.id });
        SL.toast('项目已删除', 'success');
        await loadItems();
      });
    }
  });
  eventSel.addEventListener('change', loadItems);
  document.getElementById('btn-create').addEventListener('click', function () { openEditor(null); });

  (async function init() {
    await loadEvents();
    await loadItems();
  })();
})();
