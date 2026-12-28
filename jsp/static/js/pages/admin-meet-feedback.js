(function () {
  const SL = window.SL;
  const tableEl = document.getElementById('feedback-table');
  const pagerEl = document.getElementById('feedback-pager');
  const statusSel = document.getElementById('q-status');
  let listCtrl = null;

  SL.statusOptions('feedbackStatus').forEach(function (item) {
    const opt = document.createElement('option');
    opt.value = item.value;
    opt.textContent = item.label;
    statusSel.appendChild(opt);
  });

  function openReply(row) {
    const dlg = SL.openDialog({
      title: '回复反馈',
      width: '480px',
      html:
        '<form class="el-form" id="reply-form"><div class="el-form-item is-required"><label class="el-form-item__label" style="width:80px">回复内容</label><div class="el-form-item__content"><textarea class="el-textarea__inner" name="reply" rows="4" placeholder="请输入回复内容">' + SL.esc(row.reply || '') + '</textarea></div></div></form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--primary" id="btn-reply-submit">提交回复</button>'
    });
    const formEl = dlg.body.querySelector('#reply-form');
    dlg.footer.querySelector('#btn-reply-submit').addEventListener('click', async function () {
      const reply = String(SL.fieldValue(formEl, 'reply')).trim();
      if (!reply) {
        SL.toast('请填写回复内容', 'warning');
        return;
      }
      try {
        await SL.api.post('/admin/meet/feedback/' + row.id + '/reply', { reply: reply });
        SL.toast('回复已提交', 'success');
        dlg.close();
        await listCtrl.load();
      } catch (e) { /* 统一提示 */ }
    });
  }

  listCtrl = SL.createList({
    initialQuery: { status: '', keyword: '' },
    fetcher: function (params) {
      return SL.api.get('/meet/feedback', SL.compactParams(params));
    },
    tableEl: tableEl,
    pagerEl: pagerEl,
    emptyText: '暂无反馈信息',
    columns: [
      { label: '反馈人', width: '110px', render: function (r) { return SL.esc(r.realName || r.userName || '—'); } },
      { label: '反馈内容', key: 'content' },
      { label: '联系方式', width: '130px', render: function (r) { return SL.esc(r.contact || '—'); } },
      { label: '状态', width: '100px', render: function (r) { return SL.statusTag('feedbackStatus', r.status); } },
      { label: '提交时间', width: '150px', render: function (r) { return SL.esc(SL.formatDateTime(r.createTime)); } },
      { label: '回复内容', render: function (r) { return SL.esc(r.reply || '—'); } },
      {
        label: '操作', width: '100px', align: 'center', fixed: 'right',
        render: function (r) {
          if (Number(r.status) !== SL.FEEDBACK_STATUS.CLOSED) {
            return '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-reply="' + SL.esc(r.id) + '">回复</button>';
          }
          return '<span class="muted">已关闭</span>';
        }
      }
    ]
  });

  tableEl.addEventListener('click', function (event) {
    const btn = event.target.closest('[data-reply]');
    if (!btn) return;
    const row = listCtrl.state.rows.find(function (r) { return String(r.id) === btn.getAttribute('data-reply'); });
    if (row) openReply(row);
  });

  document.getElementById('btn-search').addEventListener('click', function () {
    listCtrl.state.query.status = statusSel.value;
    listCtrl.state.query.keyword = document.getElementById('q-keyword').value.trim();
    listCtrl.search();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    statusSel.value = '';
    document.getElementById('q-keyword').value = '';
    Object.assign(listCtrl.state.query, { status: '', keyword: '' });
    listCtrl.reset();
  });
  document.getElementById('q-keyword').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') document.getElementById('btn-search').click();
  });
})();
