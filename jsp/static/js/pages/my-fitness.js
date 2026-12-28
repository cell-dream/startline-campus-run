(function () {
  const SL = window.SL;
  const termInput = document.getElementById('term-input');
  const card = document.getElementById('fitness-card');
  const grid = document.getElementById('fitness-grid');
  const emptyEl = document.getElementById('fitness-empty');
  const alertBox = document.getElementById('eligibility-alert');
  const totalEl = document.getElementById('total-score');
  const termLabel = document.getElementById('term-label');
  let detail = {};
  let qrUrl = '';
  let qrLoading = false;

  function itemsOf() {
    const source = detail || {};
    if (Array.isArray(source.items)) return source.items;
    if (Array.isArray(source.records)) return source.records;
    if (Array.isArray(source.list)) return source.list;
    return [];
  }

  function eligibilityOf() {
    const eligibility = detail ? detail.eligibility : null;
    if (eligibility === null || eligibility === undefined) return SL.pickValue(detail || {}, ['eligibilityStatus']);
    if (typeof eligibility === 'object') return eligibility.status;
    return eligibility;
  }

  function render() {
    termLabel.textContent = SL.formatTerm(termInput.value.trim());
    const total = SL.pickValue(detail || {}, ['totalScore', 'score', 'total']);
    totalEl.textContent = total === undefined || total === null ? '—' : total;
    const eligibility = eligibilityOf();
    alertBox.innerHTML =
      eligibility === null || eligibility === undefined
        ? ''
        : '<div class="el-alert el-alert--warning"><span>补测资格：' + SL.esc(SL.statusLabel('eligibilityStatus', eligibility)) + '</span></div>';
    const items = itemsOf();
    grid.hidden = items.length === 0;
    emptyEl.hidden = items.length > 0;
    grid.innerHTML = items
      .map(function (item) {
        const raw = item.rawValue !== undefined && item.rawValue !== null ? item.rawValue : item.value !== undefined && item.value !== null ? item.value : '—';
        return (
          '<div class="fitness-card">' +
          '<div class="fitness-card__name">' + SL.esc(item.projectName || item.itemName || item.name || '体测项目') + '</div>' +
          '<div class="fitness-card__value">' + SL.esc(raw) + ' <span class="muted">' + SL.esc(item.unit || '') + '</span></div>' +
          '<div class="fitness-card__row"><span>得分</span><span>' + SL.esc(item.score === null || item.score === undefined ? '—' : item.score) + '</span></div>' +
          '<div class="fitness-card__row"><span>等级</span><span>' + SL.esc(item.grade || '—') + '</span></div>' +
          '<div class="fitness-card__row"><span>状态</span>' + SL.statusTag('fitnessRecordStatus', item.status) + '</div>' +
          '</div>'
        );
      })
      .join('');
  }

  async function load() {
    SL.setLoading(card, true);
    try {
      const data = await SL.api.get('/fitness/my', SL.compactParams({ term: termInput.value.trim() }));
      detail = data || {};
    } catch (e) {
      detail = {};
    } finally {
      SL.setLoading(card, false);
      render();
    }
  }

  async function openQr() {
    if (qrLoading) return;
    const dlg = SL.openDialog({
      title: '我的体测二维码',
      width: '360px',
      html:
        '<div class="qr-dialog" id="qr-dialog-body">' +
        '<div class="el-empty" id="qr-empty"><div class="el-empty__description">暂无二维码</div></div>' +
        '<p class="qr-dialog__tip">二维码由服务端生成并缓存，体测检录时向老师出示即可。</p></div>'
    });
    qrLoading = true;
    try {
      const resp = await SL.api.blob('/fitness/qr', SL.compactParams({ term: termInput.value.trim() }));
      if (qrUrl) URL.revokeObjectURL(qrUrl);
      qrUrl = URL.createObjectURL(resp.data);
      const box = dlg.body.querySelector('#qr-dialog-body');
      box.innerHTML =
        '<img class="qr-dialog__image" src="' + qrUrl + '" alt="体测二维码" />' +
        '<p class="qr-dialog__tip">二维码由服务端生成并缓存，体测检录时向老师出示即可。</p>';
    } catch (e) {
      /* 统一提示 */
    } finally {
      qrLoading = false;
    }
  }

  document.getElementById('btn-query').addEventListener('click', load);
  document.getElementById('btn-qr').addEventListener('click', openQr);
  window.addEventListener('beforeunload', function () {
    if (qrUrl) URL.revokeObjectURL(qrUrl);
  });
  render();
  load();
})();
