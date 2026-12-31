(function () {
  const SL = window.SL;
  const collegeTable = document.getElementById('college-table');
  const majorTable = document.getElementById('major-table');
  const filterSel = document.getElementById('major-college-filter');
  let colleges = [];
  let majors = [];
  let loadingColleges = false;
  let selectedCollegeId = '';

  function filteredMajors() {
    if (!selectedCollegeId) return majors;
    return majors.filter(function (m) { return Number(m.collegeId) === Number(selectedCollegeId); });
  }

  function renderColleges() {
    SL.renderTable(collegeTable, {
      loading: loadingColleges,
      emptyText: '暂无学院',
      rows: colleges,
      columns: [
        { label: '学院名称', key: 'name' },
        { label: '代码', key: 'code', width: '80px' },
        { label: '状态', width: '80px', render: function (r) { return SL.statusTag('groupStatus', r.status); } },
        {
          label: '操作', width: '240px',
          render: function (r) {
            const enabled = Number(r.status) === 1;
            return (
              '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit-college="' + SL.esc(r.id) + '">编辑</button>' +
              '<button type="button" class="el-button el-button--' + (enabled ? 'danger' : 'success') + ' el-button--small is-plain" data-toggle-college="' + SL.esc(r.id) + '">' + (enabled ? '停用' : '启用') + '</button>' +
              '<button type="button" class="el-button el-button--danger el-button--small" data-delete-college="' + SL.esc(r.id) + '">删除</button>'
            );
          }
        }
      ]
    });
  }

  function renderMajors() {
    SL.renderTable(majorTable, {
      emptyText: '暂无专业',
      rows: filteredMajors(),
      columns: [
        { label: '专业名称', key: 'name' },
        { label: '代码', key: 'code', width: '80px' },
        { label: '所属学院', width: '110px', render: function (r) { return SL.esc(r.collegeName || '—'); } },
        { label: '状态', width: '80px', render: function (r) { return SL.statusTag('groupStatus', r.status); } },
        {
          label: '操作', width: '240px',
          render: function (r) {
            const enabled = Number(r.status) === 1;
            return (
              '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit-major="' + SL.esc(r.id) + '">编辑</button>' +
              '<button type="button" class="el-button el-button--' + (enabled ? 'danger' : 'success') + ' el-button--small is-plain" data-toggle-major="' + SL.esc(r.id) + '">' + (enabled ? '停用' : '启用') + '</button>' +
              '<button type="button" class="el-button el-button--danger el-button--small" data-delete-major="' + SL.esc(r.id) + '">删除</button>'
            );
          }
        }
      ]
    });
  }

  function refreshFilterOptions() {
    filterSel.innerHTML =
      '<option value="">全部学院</option>' +
      colleges.map(function (c) { return '<option value="' + c.id + '">' + SL.esc(c.name) + '</option>'; }).join('');
    filterSel.value = selectedCollegeId;
  }

  async function loadColleges() {
    loadingColleges = true;
    renderColleges();
    try {
      colleges = SL.toList(await SL.api.get('/admin/colleges', {}));
    } catch (e) {
      colleges = [];
    } finally {
      if (selectedCollegeId && !colleges.some(function (c) { return String(c.id) === String(selectedCollegeId); })) {
        selectedCollegeId = '';
      }
      loadingColleges = false;
      renderColleges();
      refreshFilterOptions();
    }
  }

  async function loadMajors() {
    try {
      majors = SL.toList(await SL.api.get('/admin/majors', SL.compactParams({ collegeId: selectedCollegeId })));
    } catch (e) {
      majors = [];
    }
    renderMajors();
  }

  function openCollegeDialog(row) {
    const form = Object.assign({ id: null, name: '', code: '', status: 1 }, row || {});
    const dlg = SL.openDialog({
      title: form.id ? '编辑学院' : '新增学院',
      width: '440px',
      html:
        '<form class="el-form dialog-form" id="college-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">名称</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="name" placeholder="学院名称" value="' + SL.esc(form.name) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">代码</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="code" placeholder="学院代码" value="' + SL.esc(form.code) + '" /></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:80px">启用状态</label><div class="el-form-item__content"><label class="el-switch"><input type="checkbox" name="status"' + (Number(form.status) === 1 ? ' checked' : '') + ' /><span class="el-switch__core"></span></label></div></div>' +
        '</form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--primary" id="btn-save-college">保存</button>'
    });
    const formEl = dlg.body.querySelector('#college-form');
    const validator = SL.bindForm(formEl, {
      name: [{ required: true, message: '请输入学院名称' }],
      code: [{ required: true, message: '请输入学院代码' }]
    });
    dlg.footer.querySelector('#btn-save-college').addEventListener('click', async function () {
      if (!validator.validate()) return;
      try {
        await SL.api.post('/admin/colleges/save', {
          id: form.id,
          name: SL.fieldValue(formEl, 'name'),
          code: SL.fieldValue(formEl, 'code'),
          status: formEl.querySelector('[name="status"]').checked ? 1 : 0
        });
        SL.toast(form.id ? '学院已更新' : '学院已创建', 'success');
        dlg.close();
        await loadColleges();
      } catch (e) { /* 统一提示 */ }
    });
  }

  function openMajorDialog(row) {
    const form = Object.assign({ id: null, collegeId: selectedCollegeId || null, name: '', code: '', status: 1 }, row || {});
    const options = colleges
      .map(function (c) {
        return '<option value="' + c.id + '"' + (Number(form.collegeId) === Number(c.id) ? ' selected' : '') + '>' + SL.esc(c.name) + '</option>';
      })
      .join('');
    const dlg = SL.openDialog({
      title: form.id ? '编辑专业' : '新增专业',
      width: '460px',
      html:
        '<form class="el-form dialog-form" id="major-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">所属学院</label><div class="el-form-item__content"><select class="el-select" name="collegeId"><option value="">请选择学院</option>' + options + '</select></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">名称</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="name" placeholder="专业名称" value="' + SL.esc(form.name) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">代码</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="code" placeholder="专业代码" value="' + SL.esc(form.code) + '" /></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:90px">启用状态</label><div class="el-form-item__content"><label class="el-switch"><input type="checkbox" name="status"' + (Number(form.status) === 1 ? ' checked' : '') + ' /><span class="el-switch__core"></span></label></div></div>' +
        '</form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--primary" id="btn-save-major">保存</button>'
    });
    const formEl = dlg.body.querySelector('#major-form');
    const validator = SL.bindForm(formEl, {
      collegeId: [{ required: true, message: '请选择所属学院' }],
      name: [{ required: true, message: '请输入专业名称' }],
      code: [{ required: true, message: '请输入专业代码' }]
    });
    dlg.footer.querySelector('#btn-save-major').addEventListener('click', async function () {
      if (!validator.validate()) return;
      try {
        await SL.api.post('/admin/majors/save', {
          id: form.id,
          collegeId: Number(SL.fieldValue(formEl, 'collegeId')),
          name: SL.fieldValue(formEl, 'name'),
          code: SL.fieldValue(formEl, 'code'),
          status: formEl.querySelector('[name="status"]').checked ? 1 : 0
        });
        SL.toast(form.id ? '专业已更新' : '专业已创建', 'success');
        dlg.close();
        await loadMajors();
      } catch (e) { /* 统一提示 */ }
    });
  }

  collegeTable.addEventListener('click', function (event) {
    const editBtn = event.target.closest('[data-edit-college]');
    if (editBtn) {
      const row = colleges.find(function (c) { return String(c.id) === editBtn.getAttribute('data-edit-college'); });
      if (row) openCollegeDialog(row);
      return;
    }
    const toggleBtn = event.target.closest('[data-toggle-college]');
    if (toggleBtn) {
      const row = colleges.find(function (c) { return String(c.id) === toggleBtn.getAttribute('data-toggle-college'); });
      if (!row) return;
      const enabled = Number(row.status) === 1;
      SL.confirmAction(enabled ? '确定停用该学院吗？' : '确定启用该学院吗？', async function () {
        const payload = Object.assign({}, row, { status: enabled ? 0 : 1 });
        await SL.api.post('/admin/colleges/save', payload);
        SL.toast(enabled ? '学院已停用' : '学院已启用', 'success');
        await loadColleges();
      });
      return;
    }
    const deleteBtn = event.target.closest('[data-delete-college]');
    if (deleteBtn) {
      const row = colleges.find(function (c) { return String(c.id) === deleteBtn.getAttribute('data-delete-college'); });
      if (!row) return;
      SL.confirmAction('确定删除学院「' + row.name + '」吗？存在专业、账号或公告引用时将无法删除。', async function () {
        await SL.api.post('/admin/colleges/delete', { id: row.id });
        SL.toast('学院已删除', 'success');
        await loadColleges();
        await loadMajors();
      });
    }
  });

  majorTable.addEventListener('click', function (event) {
    const editBtn = event.target.closest('[data-edit-major]');
    if (editBtn) {
      const row = majors.find(function (m) { return String(m.id) === editBtn.getAttribute('data-edit-major'); });
      if (row) openMajorDialog(row);
      return;
    }
    const toggleBtn = event.target.closest('[data-toggle-major]');
    if (toggleBtn) {
      const row = majors.find(function (m) { return String(m.id) === toggleBtn.getAttribute('data-toggle-major'); });
      if (!row) return;
      const enabled = Number(row.status) === 1;
      SL.confirmAction(enabled ? '确定停用该专业吗？' : '确定启用该专业吗？', async function () {
        const payload = Object.assign({}, row, { status: enabled ? 0 : 1 });
        await SL.api.post('/admin/majors/save', payload);
        SL.toast(enabled ? '专业已停用' : '专业已启用', 'success');
        await loadMajors();
      });
      return;
    }
    const deleteBtn = event.target.closest('[data-delete-major]');
    if (deleteBtn) {
      const row = majors.find(function (m) { return String(m.id) === deleteBtn.getAttribute('data-delete-major'); });
      if (!row) return;
      SL.confirmAction('确定删除专业「' + row.name + '」吗？存在账号引用时将无法删除。', async function () {
        await SL.api.post('/admin/majors/delete', { id: row.id });
        SL.toast('专业已删除', 'success');
        await loadMajors();
      });
    }
  });

  filterSel.addEventListener('change', function () {
    selectedCollegeId = filterSel.value;
    loadMajors();
  });
  document.getElementById('btn-college-create').addEventListener('click', function () { openCollegeDialog(null); });
  document.getElementById('btn-major-create').addEventListener('click', function () { openMajorDialog(null); });

  (async function init() {
    await loadColleges();
    await loadMajors();
  })();
})();
