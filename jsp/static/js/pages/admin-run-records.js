(function () {
  const SL = window.SL;
  const tableEl = document.getElementById('record-table');
  const pagerEl = document.getElementById('record-pager');
  let listCtrl = null;

  function distanceText(row) {
    if (row.distanceKm !== null && row.distanceKm !== undefined) return Number(row.distanceKm).toFixed(2) + ' km';
    if (row.distanceM !== null && row.distanceM !== undefined) return (Number(row.distanceM) / 1000).toFixed(2) + ' km';
    return '—';
  }

  function durationText(row) {
    if (row.durationSeconds !== null && row.durationSeconds !== undefined) return SL.formatDuration(row.durationSeconds);
    if (row.startTime && row.endTime) {
      const ms = new Date(row.endTime).getTime() - new Date(row.startTime).getTime();
      if (Number.isFinite(ms) && ms >= 0) return SL.formatDuration(ms / 1000);
    }
    return '—';
  }

  function paceText(row) {
    return SL.formatPace(row.avgPaceS !== undefined && row.avgPaceS !== null ? row.avgPaceS : row.paceSeconds);
  }

  function openDetail(row) {
    const dr = SL.openDrawer({
      title: '跑步记录明细',
      size: '420px',
      html:
        '<table class="el-descriptions__table"><tbody>' +
        '<tr><th class="el-descriptions__label">学生</th><td>' + SL.esc((row.realName || '—') + '（' + (row.studentNo || '—') + '）') + '</td></tr>' +
        '<tr><th class="el-descriptions__label">里程</th><td>' + SL.esc(distanceText(row)) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">时长</th><td>' + SL.esc(durationText(row)) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">配速</th><td>' + SL.esc(paceText(row)) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">开始时间</th><td>' + SL.esc(SL.formatDateTime(row.startTime, true)) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">结束时间</th><td>' + SL.esc(SL.formatDateTime(row.endTime, true)) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">打卡序列</th><td>' + SL.esc(row.checkpointSeq || row.checkpointIds || '—') + '</td></tr>' +
        '<tr><th class="el-descriptions__label">状态</th><td>' + SL.statusTag('runRecordStatus', row.status) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">驳回/异常说明</th><td>' + SL.esc(row.rejectReason || row.remark || '—') + '</td></tr>' +
        '</tbody></table>'
    });
    return dr;
  }

  function openReject(row) {
    const dlg = SL.openDialog({
      title: '驳回跑步记录',
      width: '440px',
      html:
        '<form class="el-form" id="reject-form"><div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">驳回原因</label><div class="el-form-item__content"><textarea class="el-textarea__inner" name="remark" rows="3" placeholder="请填写驳回原因（必填）"></textarea></div></div></form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--danger" id="btn-reject-submit">确认驳回</button>'
    });
    const formEl = dlg.body.querySelector('#reject-form');
    dlg.footer.querySelector('#btn-reject-submit').addEventListener('click', async function () {
      const remark = String(SL.fieldValue(formEl, 'remark')).trim();
      if (!remark) {
        SL.toast('请填写驳回原因', 'warning');
        return;
      }
      try {
        await SL.api.post('/admin/run/records/' + row.id + '/review', { pass: false, remark: remark });
        SL.toast('记录已驳回', 'success');
        dlg.close();
        await listCtrl.load();
      } catch (e) { /* 统一提示 */ }
    });
  }

  const statusSel = document.getElementById('q-status');
  SL.statusOptions('runRecordStatus').forEach(function (item) {
    const opt = document.createElement('option');
    opt.value = item.value;
    opt.textContent = item.label;
    statusSel.appendChild(opt);
  });
  statusSel.value = String(SL.RUN_RECORD_STATUS.PENDING);

  listCtrl = SL.createList({
    initialQuery: { status: SL.RUN_RECORD_STATUS.PENDING, keyword: '' },
    fetcher: function (params) {
      return SL.api.get('/admin/run/records', SL.compactParams(params));
    },
    tableEl: tableEl,
    pagerEl: pagerEl,
    emptyText: '暂无跑步记录',
    columns: [
      { label: '姓名', key: 'realName', width: '100px' },
      { label: '学号', key: 'studentNo', width: '110px' },
      { label: '路线 / 任务', key: 'routeName' },
      { label: '里程', width: '100px', align: 'right', render: function (r) { return SL.esc(distanceText(r)); } },
      { label: '时长', width: '110px', align: 'right', render: function (r) { return SL.esc(durationText(r)); } },
      { label: '配速', width: '100px', align: 'right', render: function (r) { return SL.esc(paceText(r)); } },
      { label: '提交时间', width: '150px', render: function (r) { return SL.esc(SL.formatDateTime(r.startTime || r.createTime)); } },
      { label: '状态', width: '110px', render: function (r) { return SL.statusTag('runRecordStatus', r.status); } },
      {
        label: '操作', width: '200px', fixed: 'right',
        render: function (r) {
          let html = '<button type="button" class="el-button el-button--small" data-detail="' + SL.esc(r.id) + '">明细</button>';
          if (Number(r.status) === 0) {
            html +=
              '<button type="button" class="el-button el-button--success el-button--small is-plain" data-approve="' + SL.esc(r.id) + '">通过</button>' +
              '<button type="button" class="el-button el-button--danger el-button--small is-plain" data-reject="' + SL.esc(r.id) + '">驳回</button>';
          }
          return html;
        }
      }
    ]
  });

  tableEl.addEventListener('click', function (event) {
    const target = event.target.closest('[data-detail],[data-approve],[data-reject]');
    if (!target) return;
    const id = target.getAttribute('data-detail') || target.getAttribute('data-approve') || target.getAttribute('data-reject');
    const row = listCtrl.state.rows.find(function (r) { return String(r.id) === String(id); });
    if (!row) return;
    if (target.hasAttribute('data-detail')) openDetail(row);
    else if (target.hasAttribute('data-approve')) {
      SL.confirmAction('确定通过该跑步记录吗？', async function () {
        await SL.api.post('/admin/run/records/' + row.id + '/review', { pass: true });
        SL.toast('记录已通过，计入完成进度', 'success');
        await listCtrl.load();
      });
    } else openReject(row);
  });

  document.getElementById('btn-search').addEventListener('click', function () {
    listCtrl.state.query.status = statusSel.value;
    listCtrl.state.query.keyword = document.getElementById('q-keyword').value.trim();
    listCtrl.search();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    statusSel.value = String(SL.RUN_RECORD_STATUS.PENDING);
    document.getElementById('q-keyword').value = '';
    Object.assign(listCtrl.state.query, { status: SL.RUN_RECORD_STATUS.PENDING, keyword: '' });
    listCtrl.reset();
  });
  document.getElementById('q-keyword').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') document.getElementById('btn-search').click();
  });
})();
