(function () {
  const SL = window.SL;
  const formEl = document.getElementById('register-form');
  const collegeEl = document.getElementById('reg-college');
  const majorEl = document.getElementById('reg-major');
  let publicKey = '';
  let submitting = false;

  function fillOptions(select, rows, placeholder) {
    select.innerHTML = '<option value="">' + SL.esc(placeholder) + '</option>';
    rows.forEach(function (item) {
      const opt = document.createElement('option');
      opt.value = item.id;
      opt.textContent = item.name;
      select.appendChild(opt);
    });
  }

  async function loadColleges() {
    try {
      const data = await SL.api.get('/org/colleges');
      fillOptions(collegeEl, SL.toList(data), '请选择学院');
    } catch (e) {
      fillOptions(collegeEl, [], '请选择学院');
    }
  }

  async function loadMajors(collegeId) {
    if (!collegeId) {
      fillOptions(majorEl, [], '请先选择学院');
      return;
    }
    try {
      const data = await SL.api.get('/org/majors', { collegeId: collegeId });
      fillOptions(majorEl, SL.toList(data), '请选择专业');
    } catch (e) {
      fillOptions(majorEl, [], '请选择专业');
    }
  }

  collegeEl.addEventListener('change', function () {
    majorEl.value = '';
    loadMajors(collegeEl.value);
  });

  async function loadPublicKey() {
    if (publicKey) return publicKey;
    const data = await SL.api.get('/auth/public-key');
    const key = (data && (data.publicKey || data.key)) || '';
    if (!key) throw new Error('服务端未返回公钥');
    publicKey = key;
    return key;
  }

  const validator = SL.bindForm(formEl, {
    username: [
      { required: true, message: '请输入用户名' },
      { min: 4, max: 20, message: '用户名长度为 4-20 位' }
    ],
    password: [
      { required: true, message: '请输入密码' },
      { min: 6, max: 32, message: '密码长度为 6-32 位' }
    ],
    confirmPassword: [
      { required: true, message: '请再次输入密码' },
      {
        validator: function (value) {
          return value !== SL.fieldValue(formEl, 'password') ? '两次输入的密码不一致' : '';
        }
      }
    ],
    realName: [{ required: true, message: '请输入真实姓名' }],
    studentNo: [
      { required: true, message: '请输入学号' },
      {
        validator: function (value) {
          return SL.isStudentNo(value) ? '' : '学号为 4-20 位数字或字母';
        }
      }
    ],
    collegeId: [{ required: true, message: '请选择学院' }],
    majorId: [{ required: true, message: '请选择专业' }],
    className: [{ required: true, message: '请输入班级' }],
    phone: [
      { required: true, message: '请输入手机号' },
      {
        validator: function (value) {
          return SL.isPhone(value) ? '' : '手机号格式不正确';
        }
      }
    ]
  });

  async function submit() {
    if (submitting) return;
    if (!validator.validate()) return;
    submitting = true;
    let requestSent = false;
    try {
      const key = await loadPublicKey();
      const encryptedPassword = await SL.encryptPassword(SL.fieldValue(formEl, 'password'), key);
      requestSent = true;
      await SL.api.post('/auth/register', {
        username: String(SL.fieldValue(formEl, 'username')).trim(),
        encryptedPassword: encryptedPassword,
        realName: String(SL.fieldValue(formEl, 'realName')).trim(),
        studentNo: String(SL.fieldValue(formEl, 'studentNo')).trim(),
        gender: Number(SL.fieldValue(formEl, 'gender') || 1),
        collegeId: Number(collegeEl.value),
        majorId: Number(majorEl.value),
        className: String(SL.fieldValue(formEl, 'className')).trim(),
        phone: String(SL.fieldValue(formEl, 'phone')).trim()
      });
      SL.toast('注册成功，请登录', 'success');
      location.href = SL.ctx() + '/login';
    } catch (e) {
      if (!requestSent) SL.toast('密码加密失败，请刷新页面重试', 'error');
      publicKey = '';
      submitting = false;
    }
  }

  document.getElementById('btn-register').addEventListener('click', submit);
  loadColleges();
  loadPublicKey().catch(function () {});
})();
