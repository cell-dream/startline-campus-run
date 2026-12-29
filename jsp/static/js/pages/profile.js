(function () {
  const SL = window.SL;
  const formEl = document.getElementById('profile-form');
  const pwdEl = document.getElementById('password-form');
  const avatarEl = document.getElementById('profile-avatar');
  const avatarFile = document.getElementById('avatar-file');
  let saving = false;
  let passwordSaving = false;

  function avatarSrc(url) {
    if (!url) return '';
    if (/^https?:\/\//i.test(url)) return url;
    return url.charAt(0) === '/' ? SL.ctx() + url : url;
  }

  function renderInfo(me) {
    document.getElementById('profile-role').textContent = SL.statusLabel('role', me.role);
    document.getElementById('pf-username').value = me.username || '';
    document.getElementById('pf-studentNo').value = me.studentNo || '';
    document.getElementById('pf-college').value = me.collegeName || '';
    document.getElementById('pf-major').value = me.majorName || '';
    document.getElementById('profile-avatar').innerHTML = me.avatar
      ? '<img src="' + SL.esc(avatarSrc(me.avatar)) + '" alt="头像" />'
      : SL.esc((me.realName || me.username || 'S').slice(0, 1));
  }

  async function loadProfile() {
    SL.setLoading(document.getElementById('profile-page'), true);
    try {
      const data = await SL.api.get('/auth/me');
      const me = (data && data.user) || data || {};
      renderInfo(me);
      formEl.querySelector('[name="realName"]').value = me.realName || '';
      formEl.querySelector('[name="phone"]').value = me.phone || '';
      formEl.querySelector('[name="className"]').value = me.className || '';
    } catch (e) {
      /* 统一提示 */
    } finally {
      SL.setLoading(document.getElementById('profile-page'), false);
    }
  }

  avatarFile.addEventListener('change', async function () {
    const raw = avatarFile.files && avatarFile.files[0];
    if (!raw) return;
    const name = raw.name.toLowerCase();
    const acceptExt = ['.png', '.jpg', '.jpeg'];
    const acceptMime = ['image/png', 'image/jpeg'];
    const mime = String(raw.type || '').toLowerCase();
    if (!acceptExt.some(function (ext) { return name.endsWith(ext); }) || acceptMime.indexOf(mime) < 0) {
      SL.toast('头像仅支持 JPG/JPEG/PNG 白名单（扩展名与文件类型需一致）', 'error');
      avatarFile.value = '';
      return;
    }
    if (raw.size > 2 * 1024 * 1024) {
      SL.toast('文件大小不能超过 2MB', 'error');
      avatarFile.value = '';
      return;
    }
    const nameEl = document.getElementById('avatar-name');
    nameEl.textContent = raw.name;
    nameEl.hidden = false;
    const form = new FormData();
    form.append('file', raw);
    try {
      const data = await SL.api.post('/auth/avatar', form);
      SL.toast('头像已上传', 'success');
      const url = (data && (data.url || data.avatar)) || '';
      if (url) {
        avatarEl.innerHTML = '<img src="' + SL.esc(avatarSrc(url)) + '" alt="头像" />';
      }
    } catch (e) {
      /* 统一提示 */
    } finally {
      avatarFile.value = '';
    }
  });

  const profileValidator = SL.bindForm(formEl, {
    realName: [{ required: true, message: '请输入真实姓名' }],
    phone: [
      { required: true, message: '请输入手机号' },
      { validator: function (v) { return SL.isPhone(v) ? '' : '手机号格式不正确'; } }
    ]
  }, saveProfile);

  async function saveProfile() {
    if (saving) return;
    if (!profileValidator.validate()) return;
    saving = true;
    try {
      await SL.api.put('/auth/me', {
        realName: String(SL.fieldValue(formEl, 'realName')).trim(),
        phone: String(SL.fieldValue(formEl, 'phone')).trim(),
        className: String(SL.fieldValue(formEl, 'className')).trim()
      });
      SL.toast('资料已保存', 'success');
      await loadProfile();
    } catch (e) {
      /* 统一提示 */
    } finally {
      saving = false;
    }
  }

  const pwdValidator = SL.bindForm(pwdEl, {
    oldPassword: [{ required: true, message: '请输入原密码' }],
    newPassword: [
      { required: true, message: '请输入新密码' },
      { min: 6, max: 32, message: '密码长度为 6-32 位' }
    ],
    confirmPassword: [
      { required: true, message: '请再次输入新密码' },
      {
        validator: function (v) {
          return v !== SL.fieldValue(pwdEl, 'newPassword') ? '两次输入的新密码不一致' : '';
        }
      }
    ]
  }, savePassword);

  async function savePassword() {
    if (passwordSaving) return;
    if (!pwdValidator.validate()) return;
    passwordSaving = true;
    try {
      await SL.api.put('/auth/password', {
        oldPassword: SL.fieldValue(pwdEl, 'oldPassword'),
        newPassword: SL.fieldValue(pwdEl, 'newPassword')
      });
      SL.toast('密码修改成功，请重新登录', 'success');
      location.href = SL.ctx() + '/login';
    } catch (e) {
      /* 统一提示 */
    } finally {
      passwordSaving = false;
    }
  }

  document.getElementById('btn-save-profile').addEventListener('click', saveProfile);
  document.getElementById('btn-save-password').addEventListener('click', savePassword);
  loadProfile();
})();
