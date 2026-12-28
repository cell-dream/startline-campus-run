(function () {
  const SL = window.SL;
  const eventId = (window.STARTLINE && window.STARTLINE.pathId) || (/\/admin\/events\/(\d+)\/groups/.exec(location.pathname) || [])[1] || '';
  const tableEl = document.getElementById('group-table');
  const subEl = document.getElementById('event-sub');
  let groups = [];
  let loading = false;

  function render() {
    SL.renderTable(tableEl, {
      columns: [
        { label: '组别名称', key: 'name' },
        { label: '距离(km)', width: '100px', align: 'right', render: function (r) { return Number(r.distanceKm || 0).toFixed(2); } },
        { label: '名额', width: '80px', align: 'right', key: 'quota' },
        { label: '已报', width: '80px', align: 'right', key: 'signedCount' },
        { label: '费用(元)', width: '100px', align: 'right', render: function (r) { return Number(r.fee || 0).toFixed(2); } },
        { label: '性别限制', width: '100px', render: function (r) { return SL.statusTag('genderLimit', r.genderLimit); } },
        { label: '状态', width: '90px', render: function (r) { return SL.statusTag('groupStatus', r.status); } },
        {
          label: '操作', width: '170px', align: 'center',
          render: function (r) {
            return (
              '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit="' + SL.esc(r.id) + '">编辑</button>' +
              '<button type="button" class="el-button el-button--danger el-button--small is-plain" data-delete="' + SL.esc(r.id) + '">删除</button>'
            );
          }
        }
      ],
      rows: groups,
      loading: loading,
      emptyText: '暂无组别'
    });
  }

  async function loadEvent() {
    try {
      const data = await SL.api.get('/events/' + eventId);
      const info = (data && data.event) || data || {};
      subEl.textContent = '赛事：' + (info.name || '');
    } catch (e) {
      subEl.textContent = '赛事 #' + eventId;
    }
  }

  async function loadGroups() {
    loading = true;
    render();
    try {
      const data = await SL.api.get('/admin/groups', { eventId: eventId });
      groups = SL.toList(data);
    } catch (e) {
      groups = [];
    } finally {
      loading = false;
      render();
    }
  }

  function openEditor(row) {
    const form = Object.assign({ id: null, name: '', distanceKm: 0, quota: 50, fee: 0, genderLimit: 0, status: 1 }, row || {});
    const genderOptions = SL.statusOptions('genderLimit')
      .map(function (item) {
        return '<option value="' + item.value + '"' + (Number(form.genderLimit) === item.value ? ' selected' : '') + '>' + item.label + '</option>';
      })
      .join('');
    const dlg = SL.openDialog({
      title: form.id ? '编辑组别' : '新增组别',
      width: '500px',
      html:
        '<form class="el-form dialog-form" id="group-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">组别名称</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="name" placeholder="如：男子 10 公里" value="' + SL.esc(form.name) + '" /></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">距离(km)</label><div class="el-form-item__content"><div class="el-input-number" data-step="0.5" data-precision="2"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="distanceKm" min="0" step="0.5" value="' + SL.esc(form.distanceKm) + '" /><button type="button" class="el-input-number__increase">+</button></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">名额</label><div class="el-form-item__content"><div class="el-input-number" data-step="10"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="quota" min="0" step="10" value="' + SL.esc(form.quota) + '" /><button type="button" class="el-input-number__increase">+</button></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">费用(元)</label><div class="el-form-item__content"><div class="el-input-number" data-step="5" data-precision="2"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="fee" min="0" step="5" value="' + SL.esc(form.fee) + '" /><button type="button" class="el-input-number__increase">+</button></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">性别限制</label><div class="el-form-item__content"><select class="el-select" name="genderLimit" style="width:160px">' + genderOptions + '</select></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">启用状态</label><div class="el-form-item__content"><label class="el-switch"><input type="checkbox" name="status"' + (Number(form.status) === 1 ? ' checked' : '') + ' /><span class="el-switch__core"></span></label></div></div>' +
        '</form>',
      footerHtml:
        '<button type="button" class="el-button" data-dialog-close>取消</button>' +
        '<button type="button" class="el-button el-button--primary" id="btn-save-group">保存</button>'
    });
    const formEl = dlg.body.querySelector('#group-form');
    const validator = SL.bindForm(formEl, {
      name: [{ required: true, message: '请输入组别名称' }],
      quota: [{ required: true, message: '请输入名额' }]
    });
    dlg.footer.querySelector('#btn-save-group').addEventListener('click', async function () {
      if (!validator.validate()) return;
      try {
        await SL.api.post('/admin/groups/save', {
          id: form.id,
          eventId: Number(eventId),
          name: SL.fieldValue(formEl, 'name'),
          distanceKm: Number(SL.fieldValue(formEl, 'distanceKm') || 0),
          quota: Number(SL.fieldValue(formEl, 'quota') || 0),
          fee: Number(SL.fieldValue(formEl, 'fee') || 0),
          genderLimit: Number(SL.fieldValue(formEl, 'genderLimit') || 0),
          status: formEl.querySelector('[name="status"]').checked ? 1 : 0
        });
        SL.toast(form.id ? '组别已更新' : '组别已创建', 'success');
        dlg.close();
        await loadGroups();
      } catch (e) {
        /* 统一提示 */
      }
    });
  }

  tableEl.addEventListener('click', function (event) {
    const editBtn = event.target.closest('[data-edit]');
    if (editBtn) {
      const row = groups.find(function (g) { return String(g.id) === editBtn.getAttribute('data-edit'); });
      if (row) openEditor(row);
      return;
    }
    const delBtn = event.target.closest('[data-delete]');
    if (delBtn) {
      const row = groups.find(function (g) { return String(g.id) === delBtn.getAttribute('data-delete'); });
      if (row) {
        SL.confirmAction('确定删除该组别吗？已有报名时后端将拒绝删除。', async function () {
          await SL.api.post('/admin/groups/delete', { id: row.id });
          SL.toast('组别已删除', 'success');
          await loadGroups();
        });
      }
    }
  });

  document.getElementById('btn-back').addEventListener('click', function () {
    location.href = SL.ctx() + '/admin/events';
  });
  document.getElementById('btn-create').addEventListener('click', function () { openEditor(null); });

  (async function init() {
    await Promise.all([loadEvent(), loadGroups()]);
  })();
})();
