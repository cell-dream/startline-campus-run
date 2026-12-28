(function () {
  const SL = window.SL;
  const tableEl = document.getElementById('eligibility-table');
  const pagerEl = document.getElementById('eligibility-pager');
  const statusSel = document.getElementById('q-status');
  let listCtrl = null;

  SL.statusOptions('eligibilityStatus').forEach(function (item) {
    const opt = document.createElement('option');
    opt.value = item.value;
    opt.textContent = item.label;
    statusSel.appendChild(opt);
  });

  function openReject(row) {
    const dlg = SL.openDialog({
      title: '补测资格不通过',
      width: '440px',
      html:
        '<form class="el-form" id="reject-form"><div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">审核意见</label><div class="el-form-item__content"><textarea class="el-textarea__inner" name="remark" rows="3" placeholder="请填写不通过原因（必填）"></textarea></div></div></form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--danger" id="btn-reject-submit">确认不通过</button>'
    });
    const formEl = dlg.body.querySelector('#reject-form');
    dlg.footer.querySelector('#btn-reject-submit').addEventListener('click', async function () {
      const remark = String(SL.fieldValue(formEl, 'remark')).trim();
      if (!remark) {
        SL.toast('请填写审核意见', 'warning');
        return;
      }
      try {
        await SL.api.post('/admin/fitness/eligibility/review', { id: row.id, pass: false, remark: remark });
        SL.toast('补测资格已驳回', 'success');
        dlg.close();
        await listCtrl.load();
      } catch (e) { /* 统一提示 */ }
    });
  }

  listCtrl = SL.createList({
    initialQuery: { term: '', status: '' },
    fetcher: function (params) {
      return SL.api.get('/admin/fitness/eligibility', SL.compactParams(params));
    },
    tableEl: tableEl,
    pagerEl: pagerEl,
    emptyText: '暂无补测资格记录',
    columns: [
      { label: '学号', key: 'studentNo', width: '120px' },
      { label: '姓名', key: 'realName', width: '110px' },
      { label: '学期', width: '180px', render: function (r) { return SL.esc(SL.formatTerm(r.term)); } },
      { label: '原因', key: 'reason' },
      { label: '审核状态', width: '110px', render: function (r) { return SL.statusTag('eligibilityStatus', r.status); } },
      {
        label: '操作', width: '170px', align: 'center', fixed: 'right',
        render: function (r) {
          if (Number(r.status) === SL.FITNESS_ELIGIBILITY_STATUS.PENDING) {
            return (
              '<button type="button" class="el-button el-button--success el-button--small is-plain" data-approve="' + SL.esc(r.id) + '">通过</button>' +
              '<button type="button" class="el-button el-button--danger el-button--small is-plain" data-reject="' + SL.esc(r.id) + '">不通过</button>'
            );
          }
          return '<span class="muted">已处理</span>';
        }
      }
    ]
  });

  tableEl.addEventListener('click', function (event) {
    const target = event.target.closest('[data-approve],[data-reject]');
    if (!target) return;
    const id = target.getAttribute('data-approve') || target.getAttribute('data-reject');
    const row = listCtrl.state.rows.find(function (r) { return String(r.id) === String(id); });
    if (!row) return;
    if (target.hasAttribute('data-approve')) {
      SL.confirmAction('确定通过该补测资格申请吗？', async function () {
        await SL.api.post('/admin/fitness/eligibility/review', { id: row.id, pass: true });
        SL.toast('补测资格已通过', 'success');
        await listCtrl.load();
      });
    } else {
      openReject(row);
    }
  });

  document.getElementById('btn-search').addEventListener('click', function () {
    listCtrl.state.query.term = document.getElementById('q-term').value.trim();
    listCtrl.state.query.status = statusSel.value;
    listCtrl.search();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    document.getElementById('q-term').value = '';
    statusSel.value = '';
    Object.assign(listCtrl.state.query, { term: '', status: '' });
    listCtrl.reset();
  });
  document.getElementById('q-term').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') document.getElementById('btn-search').click();
  });
})();
