(function () {
  const SL = window.SL;
  const formEl = document.getElementById('login-form');
  let submitting = false;
  let captchaLoading = false;
  let publicKey = '';
  let captchaKey = '';
  let slider = null;
  let captchaDialog = null;
  let activeCaptcha = null;

  function roleHome(role) {
    if (Number(role) === 0) return '/events';
    if (Number(role) === 1) return '/admin/dashboard';
    if (Number(role) === 2) return '/referee/checkin';
    return '/events';
  }

  const validator = SL.bindForm(formEl, {
    username: [{ required: true, message: '请输入学号或用户名' }],
    password: [{ required: true, message: '请输入密码' }]
  });

  async function loadPublicKey() {
    if (publicKey) return publicKey;
    const data = await SL.api.get('/auth/public-key');
    const key = (data && (data.publicKey || data.key)) || '';
    if (!key) throw new Error('服务端未返回公钥');
    publicKey = key;
    return key;
  }

  async function loadCaptcha() {
    captchaLoading = true;
    if (slider) slider.setLoading(true);
    try {
      const data = await SL.api.get('/auth/captcha', { t: Date.now() });
      const captcha = {
        captchaKey: (data && data.captchaKey) || '',
        bgImage: SL.normalizeCaptchaImage(data && data.bgImage),
        pieceImage: SL.normalizeCaptchaImage(data && data.pieceImage),
        bgWidth: Number(data && data.bgWidth) || 300,
        bgHeight: Number(data && data.bgHeight) || 160,
        pieceSize: Number(data && data.pieceSize) || 46,
        pieceY: Number(data && data.pieceY) || 0
      };
      captchaKey = captcha.captchaKey;
      if (slider) slider.setCaptcha(captcha);
    } catch (e) {
      captchaKey = '';
      if (slider) slider.clear();
    } finally {
      captchaLoading = false;
      if (slider) slider.setLoading(false);
    }
  }

  function buildCaptchaDialog() {
    const dialog = SL.openDialog({
      title: '安全验证',
      width: 'min(400px, 92vw)',
      dialogClass: 'login-captcha-dialog',
      closeOnClickModal: false,
      html:
        '<p class="captcha-dialog-tip">请拖动滑块完成拼图，验证通过后自动登录</p>' +
        '<div id="slider-captcha-host"></div>',
      footerHtml: '<button type="button" class="el-button" data-captcha-cancel>取消</button>',
      onClose: function () {
        if (submitting) return;
        if (slider) slider.reset();
        captchaDialog = null;
      }
    });
    captchaDialog = dialog;
    const host = dialog.body.querySelector('#slider-captcha-host');
    slider = SL.SliderCaptcha(host, {
      onConfirm: handleSlideConfirm,
      onRefresh: loadCaptcha
    });
    const cancelBtn = dialog.footer.querySelector('[data-captcha-cancel]');
    cancelBtn.addEventListener('click', function () {
      if (submitting) return;
      dialog.close();
    });
    slider.setLoading(true);
  }

  async function submit() {
    if (submitting || captchaDialog) return;
    if (!validator.validate()) return;
    buildCaptchaDialog();
    try {
      await Promise.all([loadCaptcha(), loadPublicKey()]);
    } catch (e) {
      if (captchaDialog) captchaDialog.close();
      SL.toast('安全验证初始化失败，请刷新页面重试', 'error');
    }
  }

  async function handleSlideConfirm(x) {
    if (submitting) return;
    submitting = true;
    let requestSent = false;
    const username = SL.fieldValue(formEl, 'username');
    const password = SL.fieldValue(formEl, 'password');
    try {
      const key = await loadPublicKey();
      const encryptedPassword = await SL.encryptPassword(password, key);
      requestSent = true;
      const data = await SL.api.post('/auth/login', {
        username: String(username || '').trim(),
        encryptedPassword: encryptedPassword,
        captchaKey: captchaKey,
        captchaX: x
      });
      const info = (data && data.user) || {};
      try {
        sessionStorage.setItem('startline_intro_pending', '1');
      } catch (e) {
        /* ignore */
      }
      if (captchaDialog) captchaDialog.close();
      SL.toast('登录成功', 'success');
      const query = (window.STARTLINE && window.STARTLINE.query) || {};
      const urlQuery = new URLSearchParams(location.search);
      const rawRedirect = query.redirect || urlQuery.get('redirect') || '';
      const redirect = typeof rawRedirect === 'string' && rawRedirect.charAt(0) === '/' && rawRedirect.indexOf('//') !== 0 ? rawRedirect : '';
      const target = redirect || roleHome(info.role);
      location.href = SL.ctx() + target;
    } catch (e) {
      if (!requestSent) SL.toast('密码加密失败，请刷新页面重试', 'error');
      publicKey = '';
      if (slider) slider.reset();
      if (captchaDialog) {
        await loadCaptcha();
      }
      submitting = false;
    }
  }

  document.getElementById('btn-login').addEventListener('click', submit);
  formEl.querySelector('[name="password"]').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') submit();
  });
})();
