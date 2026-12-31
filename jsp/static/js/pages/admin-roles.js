(function () {
  const SL = window.SL;
  const tableEl = document.getElementById('role-table');
  const pagerEl = document.getElementById('role-pager');
  const collegeSel = document.getElementById('q-college');
  const majorSel = document.getElementById('q-major');
  const roleSel = document.getElementById('q-role');
  const currentUserId = window.STARTLINE && window.STARTLINE.user ? window.STARTLINE.user.id : null;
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

  function roleTag(role) {
    const value = Number(role);
    if (value === 1) return '<span class="el-tag el-tag--success">管理员</span>';
    if (value === 2) return '<span class="el-tag el-tag--warning">裁判/录入员</span>';
    return '<span class="el-tag el-tag--info">学生</span>';
  }

  function roleLabel(role) {
    const value = Number(role);
    if (value === 1) return '管理员';
    if (value === 2) return '裁判/录入员';
    return '学生';
  }

  function openEditor(row) {
    const form = Object.assign(
      { id: null, username: '', realName: '', role: 0, studentNo: '', gender: 1, collegeId: null, majorId: null, className: '', phone: '' },
      row || {}
    );
    const isSelf = form.id !== null && currentUserId !== null && String(form.id) === String(currentUserId);
    const isExistingAdmin = form.id !== null && Number(form.role) === 1;
    const roleOptionsHtml = isExistingAdmin
      ? '<option value="1" selected>管理员</option>'
      : '<option value="0"' + (Number(form.role) === 0 ? ' selected' : '') + '>学生</option>' +
        '<option value="2"' + (Number(form.role) === 2 ? ' selected' : '') + '>裁判/录入员</option>';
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
      title: form.id ? '编辑账号' : '新增账号',
      width: '560px',
      html:
        (form.id ? '' : '<p class="muted" style="margin-bottom:10px">新增账号默认初始密码为 123456，请提醒使用人登录后及时修改。</p>') +
        (form.id ? '' : '<p class="muted" style="margin-bottom:10px">系统仅保留一个管理员账号，新增账号只能选择学生或裁判/录入员角色。</p>') +
        (isSelf ? '<p class="muted" style="margin-bottom:10px">当前登录账号不能修改自己的管理员角色或禁用自己。</p>' : '') +
        '<form class="el-form dialog-form" id="role-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">账号</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="username" placeholder="登录账号" value="' + SL.esc(form.username) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">姓名</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="realName" placeholder="真实姓名" value="' + SL.esc(form.realName) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">角色</label><div class="el-form-item__content"><select class="el-select" name="role"' + (isSelf ? ' disabled' : '') + '>' +
        roleOptionsHtml +
        '</select></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:80px">性别</label><div class="el-form-item__content"><select class="el-select" name="gender">' +
        '<option value="0"' + (Number(form.gender) === 0 ? ' selected' : '') + '>未知</option>' +
        '<option value="1"' + (Number(form.gender) === 1 ? ' selected' : '') + '>男</option>' +
        '<option value="2"' + (Number(form.gender) === 2 ? ' selected' : '') + '>女</option>' +
        '</select></div></div>' +
        '<div class="el-form-item" data-role-field><label class="el-form-item__label" style="width:80px">学号</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="studentNo" placeholder="学生必填，其他角色选填" value="' + SL.esc(form.studentNo || '') + '" /></div></div></div>' +
        '<div class="el-form-item" data-role-field><label class="el-form-item__label" style="width:80px">学院</label><div class="el-form-item__content"><select class="el-select" name="collegeId"><option value="">请选择学院</option>' + collegeOptions + '</select></div></div>' +
        '<div class="el-form-item" data-role-field><label class="el-form-item__label" style="width:80px">专业</label><div class="el-form-item__content"><select class="el-select" name="majorId"><option value="">请选择专业</option>' + majorOptions + '</select></div></div>' +
        '<div class="el-form-item" data-role-field><label class="el-form-item__label" style="width:80px">班级</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="className" placeholder="学生必填，如：软件技术2501" value="' + SL.esc(form.className || '') + '" /></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:80px">手机号</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="phone" maxlength="11" placeholder="学生必填，其他角色选填" value="' + SL.esc(form.phone || '') + '" /></div></div></div>' +
        '</form>',
      footerHtml:
        '<button type="button" class="el-button" data-dialog-close>取消</button>' +
        '<button type="button" class="el-button el-button--primary" id="btn-save-role">保存</button>'
    });
    const formEl = dlg.body.querySelector('#role-form');
    const roleField = formEl.querySelector('[name="role"]');
    const collegeField = formEl.querySelector('[name="collegeId"]');
    const majorField = formEl.querySelector('[name="majorId"]');
    const rules = {
      username: [{ required: true, message: '请输入登录账号' }],
      realName: [{ required: true, message: '请输入真实姓名' }],
      phone: [
        { required: false, message: '请输入手机号' },
        { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确' }
      ]
    };
    function syncRoleFields() {
      const isStudent = roleField.value === '0';
      rules.studentNo = isStudent ? [{ required: true, message: '请输入学号' }] : [];
      rules.collegeId = isStudent ? [{ required: true, message: '请选择学院' }] : [];
      rules.majorId = isStudent ? [{ required: true, message: '请选择专业' }] : [];
      rules.className = isStudent ? [{ required: true, message: '请输入班级' }] : [];
      rules.phone[0].required = isStudent;
      formEl.querySelectorAll('[data-role-field]').forEach(function (item) {
        item.classList.toggle('is-required', isStudent);
      });
    }
    roleField.addEventListener('change', function () {
      syncRoleFields();
      validator.clearError('studentNo');
      validator.clearError('collegeId');
      validator.clearError('majorId');
      validator.clearError('className');
      validator.clearError('phone');
    });
    collegeField.addEventListener('change', function () {
      const cid = collegeField.value;
      const rows = majors.filter(function (m) { return Number(m.collegeId) === Number(cid); });
      majorField.innerHTML =
        '<option value="">请选择专业</option>' +
        rows.map(function (m) { return '<option value="' + m.id + '">' + SL.esc(m.name) + '</option>'; }).join('');
    });
    const validator = SL.bindForm(formEl, rules);
    syncRoleFields();
    dlg.footer.querySelector('#btn-save-role').addEventListener('click', async function () {
      if (!validator.validate()) return;
      const role = isSelf ? 1 : Number(roleField.value);
      try {
        await SL.api.post('/admin/roles/save', {
          id: form.id,
          username: SL.fieldValue(formEl, 'username'),
          realName: SL.fieldValue(formEl, 'realName'),
          role: role,
          gender: Number(SL.fieldValue(formEl, 'gender') || 0),
          studentNo: SL.fieldValue(formEl, 'studentNo').trim() || null,
          collegeId: collegeField.value ? Number(collegeField.value) : null,
          majorId: majorField.value ? Number(majorField.value) : null,
          className: SL.fieldValue(formEl, 'className').trim() || null,
          phone: SL.fieldValue(formEl, 'phone').trim() || null
        });
        SL.toast(form.id ? '账号信息已更新' : '账号已创建', 'success');
        dlg.close();
        await listCtrl.load();
      } catch (e) {
        /* 统一提示 */
      }
    });
  }

  listCtrl = SL.createList({
    initialQuery: { keyword: '', role: '', collegeId: '', majorId: '' },
    fetcher: function (params) {
      return SL.api.get('/admin/roles', SL.compactParams(params));
    },
    tableEl: tableEl,
    pagerEl: pagerEl,
    emptyText: '暂无账号数据',
    columns: [
      { label: '账号', key: 'username', width: '110px' },
      { label: '姓名', key: 'realName', width: '90px' },
      { label: '角色', width: '120px', render: function (r) { return roleTag(r.role); } },
      { label: '学号', width: '110px', render: function (r) { return r.studentNo ? SL.esc(r.studentNo) : '—'; } },
      { label: '学院', render: function (r) { return r.collegeName ? SL.esc(r.collegeName) : '—'; } },
      { label: '专业', render: function (r) { return r.majorName ? SL.esc(r.majorName) : '—'; } },
      { label: '班级', width: '130px', render: function (r) { return r.className ? SL.esc(r.className) : '—'; } },
      { label: '手机号', width: '120px', render: function (r) { return r.phone ? SL.esc(r.phone) : '—'; } },
      { label: '状态', width: '84px', render: function (r) { return SL.statusTag('userStatus', r.status); } },
      {
        label: '操作', width: '170px', fixed: 'right',
        render: function (r) {
          const enabled = Number(r.status) === 1;
          const isSelf = currentUserId !== null && String(r.id) === String(currentUserId);
          return (
            '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit="' + SL.esc(r.id) + '">编辑</button>' +
            (isSelf ? '' :
              '<button type="button" class="el-button el-button--' + (enabled ? 'danger' : 'success') + ' el-button--small is-plain" data-toggle="' + SL.esc(r.id) + '">' + (enabled ? '禁用' : '启用') + '</button>')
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
      SL.confirmAction(enabled ? '确定禁用该账号吗？' : '确定启用该账号吗？', async function () {
        await SL.api.post('/admin/roles/status', { id: row.id, status: enabled ? 0 : 1 });
        SL.toast(enabled ? '已禁用' : '已启用', 'success');
        await listCtrl.load();
      });
    }
  });

  collegeSel.addEventListener('change', refreshQueryMajors);
  document.getElementById('btn-search').addEventListener('click', function () {
    listCtrl.state.query.keyword = document.getElementById('q-keyword').value.trim();
    listCtrl.state.query.role = roleSel.value;
    listCtrl.state.query.collegeId = collegeSel.value;
    listCtrl.state.query.majorId = majorSel.value;
    listCtrl.search();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    document.getElementById('q-keyword').value = '';
    roleSel.value = '';
    collegeSel.value = '';
    refreshQueryMajors();
    Object.assign(listCtrl.state.query, { keyword: '', role: '', collegeId: '', majorId: '' });
    listCtrl.reset();
  });
  document.getElementById('q-keyword').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') document.getElementById('btn-search').click();
  });
  document.getElementById('btn-create').addEventListener('click', function () { openEditor(null); });

  (async function init() {
    await loadOrg();
    await listCtrl.load();
  })();
})();
