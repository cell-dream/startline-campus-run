(function () {
  const SL = window.SL;
  const tableEl = document.getElementById('student-table');
  const pagerEl = document.getElementById('student-pager');
  const collegeSel = document.getElementById('q-college');
  const majorSel = document.getElementById('q-major');
  let colleges = [];
  let majors = [];
  let listCtrl = null;

  function fillSelect(sel, rows, placeholder) {
    sel.innerHTML = '<option value="">' + SL.esc(placeholder) + '</option>';
    rows.forEach(function (item) {
      const opt = document.createElement('option');
      opt.value = item.id;
      opt.textContent = item.name;
      sel.appendChild(opt);
    });
  }

  function refreshQueryMajors() {
    const cid = collegeSel.value;
    const rows = cid ? majors.filter(function (m) { return Number(m.collegeId) === Number(cid); }) : majors;
    fillSelect(majorSel, rows, '专业');
  }

  async function loadOrg() {
    try {
      const results = await Promise.all([
        SL.api.get('/admin/colleges').catch(function () { return { list: [] }; }),
        SL.api.get('/admin/majors').catch(function () { return { list: [] }; })
      ]);
      colleges = SL.toList(results[0]);
      majors = SL.toList(results[1]);
    } catch (e) {
      colleges = [];
      majors = [];
    }
    fillSelect(collegeSel, colleges, '学院');
    refreshQueryMajors();
  }

  function openEditor(row) {
    const form = Object.assign(
      { id: null, username: '', realName: '', studentNo: '', gender: 1, collegeId: null, majorId: null, className: '', phone: '' },
      row || {}
    );
    const collegeOptions = colleges
      .map(function (c) {
        return '<option value="' + c.id + '"' + (Number(form.collegeId) === Number(c.id) ? ' selected' : '') + '>' + SL.esc(c.name) + '</option>';
      })
      .join('');
    const majorOptions = majors
      .filter(function (m) { return Number(m.collegeId) === Number(form.collegeId); })
      .map(function (m) {
        return '<option value="' + m.id + '"' + (Number(form.majorId) === Number(m.id) ? ' selected' : '') + '>' + SL.esc(m.name) + '</option>';
      })
      .join('');
    const dlg = SL.openDialog({
      title: form.id ? '编辑学生' : '新增学生',
      width: '540px',
      html:
        (form.id ? '' : '<p class="muted" style="margin-bottom:10px">新增学生默认初始密码为 123456，请提醒学生登录后及时修改。</p>') +
        '<form class="el-form dialog-form" id="student-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">账号</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="username" placeholder="登录账号" value="' + SL.esc(form.username) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">姓名</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="realName" placeholder="真实姓名" value="' + SL.esc(form.realName) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">学号</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="studentNo" placeholder="学号" value="' + SL.esc(form.studentNo) + '" /></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:80px">性别</label><div class="el-form-item__content"><div class="el-radio-group">' +
        '<label class="el-radio"><input type="radio" name="gender" value="1"' + (Number(form.gender) !== 2 ? ' checked' : '') + ' /><span>男</span></label>' +
        '<label class="el-radio"><input type="radio" name="gender" value="2"' + (Number(form.gender) === 2 ? ' checked' : '') + ' /><span>女</span></label>' +
        '</div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">学院</label><div class="el-form-item__content"><select class="el-select" name="collegeId"><option value="">请选择学院</option>' + collegeOptions + '</select></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">专业</label><div class="el-form-item__content"><select class="el-select" name="majorId"><option value="">请选择专业</option>' + majorOptions + '</select></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">班级</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="className" placeholder="如：软件技术2501" value="' + SL.esc(form.className) + '" /></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:80px">手机号</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="phone" maxlength="11" placeholder="手机号" value="' + SL.esc(form.phone) + '" /></div></div></div>' +
        '</form>',
      footerHtml:
        '<button type="button" class="el-button" data-dialog-close>取消</button>' +
        '<button type="button" class="el-button el-button--primary" id="btn-save-student">保存</button>'
    });
    const formEl = dlg.body.querySelector('#student-form');
    const collegeField = formEl.querySelector('[name="collegeId"]');
    const majorField = formEl.querySelector('[name="majorId"]');
    collegeField.addEventListener('change', function () {
      const cid = collegeField.value;
      const rows = majors.filter(function (m) { return Number(m.collegeId) === Number(cid); });
      majorField.innerHTML =
        '<option value="">请选择专业</option>' +
        rows.map(function (m) { return '<option value="' + m.id + '">' + SL.esc(m.name) + '</option>'; }).join('');
    });
    const validator = SL.bindForm(formEl, {
      username: [{ required: true, message: '请输入登录账号' }],
      realName: [{ required: true, message: '请输入真实姓名' }],
      studentNo: [{ required: true, message: '请输入学号' }],
      collegeId: [{ required: true, message: '请选择学院' }],
      majorId: [{ required: true, message: '请选择专业' }],
      className: [{ required: true, message: '请输入班级' }]
    });
    dlg.footer.querySelector('#btn-save-student').addEventListener('click', async function () {
      if (!validator.validate()) return;
      try {
        await SL.api.post('/admin/students/save', {
          id: form.id,
          username: SL.fieldValue(formEl, 'username'),
          realName: SL.fieldValue(formEl, 'realName'),
          studentNo: SL.fieldValue(formEl, 'studentNo'),
          gender: Number(SL.fieldValue(formEl, 'gender') || 1),
          collegeId: Number(collegeField.value),
          majorId: Number(majorField.value),
          className: SL.fieldValue(formEl, 'className'),
          phone: SL.fieldValue(formEl, 'phone')
        });
        SL.toast(form.id ? '学生信息已更新' : '学生已创建', 'success');
        dlg.close();
        await listCtrl.load();
      } catch (e) {
        /* 统一提示 */
      }
    });
  }

  async function openImport() {
    SL.openImportDialog({
      title: '批量导入学生',
      templateName: '学生导入模板.xlsx',
      downloadTemplate: function () { return SL.api.blob('/admin/students/import/template', {}); },
      submitImport: function (file) {
        const fd = new FormData();
        fd.append('file', file);
        return SL.api.post('/admin/students/import', fd);
      },
      onImported: function () { listCtrl.load(); }
    });
  }

  listCtrl = SL.createList({
    initialQuery: { keyword: '', collegeId: '', majorId: '' },
    fetcher: function (params) {
      return SL.api.get('/admin/students', SL.compactParams(params));
    },
    tableEl: tableEl,
    pagerEl: pagerEl,
    emptyText: '暂无学生数据',
    columns: [
      { label: '学号', key: 'studentNo', width: '110px' },
      { label: '姓名', key: 'realName', width: '100px' },
      { label: '性别', width: '70px', render: function (r) { return r.gender === 2 ? '女' : r.gender === 1 ? '男' : '—'; } },
      { label: '账号', key: 'username', width: '110px' },
      { label: '学院', key: 'collegeName' },
      { label: '专业', key: 'majorName' },
      { label: '班级', key: 'className', width: '130px' },
      { label: '手机号', key: 'phone', width: '120px' },
      { label: '状态', width: '90px', render: function (r) { return SL.statusTag('userStatus', r.status); } },
      {
        label: '操作', width: '170px', fixed: 'right',
        render: function (r) {
          const enabled = Number(r.status) === 1;
          return (
            '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit="' + SL.esc(r.id) + '">编辑</button>' +
            '<button type="button" class="el-button el-button--' + (enabled ? 'danger' : 'success') + ' el-button--small is-plain" data-toggle="' + SL.esc(r.id) + '">' + (enabled ? '禁用' : '启用') + '</button>'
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
      SL.confirmAction(enabled ? '确定禁用该学生账号吗？' : '确定启用该学生账号吗？', async function () {
        await SL.api.post('/admin/students/status', { id: row.id, status: enabled ? 0 : 1 });
        SL.toast(enabled ? '已禁用' : '已启用', 'success');
        await listCtrl.load();
      });
    }
  });

  collegeSel.addEventListener('change', refreshQueryMajors);
  document.getElementById('btn-search').addEventListener('click', function () {
    listCtrl.state.query.keyword = document.getElementById('q-keyword').value.trim();
    listCtrl.state.query.collegeId = collegeSel.value;
    listCtrl.state.query.majorId = majorSel.value;
    listCtrl.search();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    document.getElementById('q-keyword').value = '';
    collegeSel.value = '';
    refreshQueryMajors();
    Object.assign(listCtrl.state.query, { keyword: '', collegeId: '', majorId: '' });
    listCtrl.reset();
  });
  document.getElementById('q-keyword').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') document.getElementById('btn-search').click();
  });
  document.getElementById('btn-create').addEventListener('click', function () { openEditor(null); });
  document.getElementById('btn-import').addEventListener('click', openImport);

  (async function init() {
    await loadOrg();
    await listCtrl.load();
  })();
})();
