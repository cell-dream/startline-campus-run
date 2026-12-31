(function () {
  const SL = window.SL;
  const tableEl = document.getElementById('reg-table');
  const pagerEl = document.getElementById('reg-pager');
  const eventSel = document.getElementById('q-event');
  const recheckBtn = document.getElementById('btn-recheck');
  let listCtrl = null;
  let rechecking = false;

  function refreshRecheckButton() {
    if (recheckBtn) recheckBtn.disabled = !eventSel.value || rechecking;
  }

  function fillStatus() {
    const sel = document.getElementById('q-status');
    SL.statusOptions('registrationStatus').forEach(function (item) {
      const opt = document.createElement('option');
      opt.value = item.value;
      opt.textContent = item.label;
      sel.appendChild(opt);
    });
  }

  async function loadEvents() {
    try {
      const data = await SL.api.get('/events', { page: 1, size: 100 });
      const rows = SL.toList(data);
      eventSel.innerHTML =
        '<option value="">选择赛事</option>' +
        rows
          .map(function (item) {
            return '<option value="' + SL.esc(item.id) + '">' + SL.esc(item.name) + '</option>';
          })
          .join('');
      // 保留查询参数中的 eventId/status
      const query = (window.STARTLINE && window.STARTLINE.query) || {};
      if (query.eventId) eventSel.value = query.eventId;
      if (query.status !== undefined && query.status !== '') document.getElementById('q-status').value = query.status;
      if (query.keyword) document.getElementById('q-keyword').value = query.keyword;
      refreshRecheckButton();
    } catch (e) {
      eventSel.innerHTML = '<option value="">选择赛事</option>';
      refreshRecheckButton();
    }
  }

  function timelineHtml(logs) {
    if (!logs.length) {
      return '<ul class="el-timeline"><li class="el-timeline-item"><div class="el-timeline-item__content">暂无状态变更记录</div></li></ul>';
    }
    return (
      '<ul class="el-timeline">' +
      logs
        .map(function (log, index) {
          return (
            '<li class="el-timeline-item' + (index === 0 ? ' el-timeline-item--primary' : '') + '">' +
            '<div class="el-timeline-item__timestamp">' + SL.esc(SL.formatDateTime(log.operateTime)) + '</div>' +
            '<div class="el-timeline-item__content">' +
            '<div class="status-timeline__head"><span class="status-timeline__biz">' + SL.esc(log.bizLabel || '') + '</span>' +
            '<strong>' + SL.esc(log.fromLabel || '') + ' → ' + SL.esc(log.toLabel || '') + '</strong>' +
            '<span class="status-timeline__operator">操作人：' + SL.esc(log.operatorName || log.operatorUsername || '—') + '</span></div>' +
            (log.reason ? '<div class="status-timeline__reason">' + SL.esc(log.reason) + '</div>' : '') +
            '</div></li>'
          );
        })
        .join('') +
      '</ul>'
    );
  }

  async function openDetail(row) {
    const dlg = SL.openDialog({
      title: '报名详情与状态变更记录',
      width: '680px',
      html: '<div id="reg-detail-body" style="min-height:120px"></div>'
    });
    const body = dlg.body.querySelector('#reg-detail-body');
    SL.setLoading(body, true);
    try {
      const types = ['REGISTRATION', 'CHECKIN', 'RESULT'];
      const results = await Promise.all(
        [SL.api.get('/admin/registrations/' + row.id)].concat(
          types.map(function (type) {
            return SL.api.get('/status-logs', { bizType: type, bizId: row.id }).catch(function () { return { list: [] }; });
          })
        )
      );
      const detail = (results[0] && results[0].registration) || {};
      const logs = results
        .slice(1)
        .map(function (r) { return (r && r.list) || []; })
        .reduce(function (all, part) { return all.concat(part); }, [])
        .sort(function (a, b) {
          return String(b.operateTime || '').localeCompare(String(a.operateTime || '')) || Number(b.id || 0) - Number(a.id || 0);
        });
      const cancelInfo = detail.cancelReason
        ? '<tr><th class="el-descriptions__label">取消申请原因</th><td colspan="3">' + SL.esc(detail.cancelReason) +
          (detail.cancelApplyTime ? '（申请时间：' + SL.esc(SL.formatDateTime(detail.cancelApplyTime)) + '）' : '') + '</td></tr>'
        : '';
      SL.setLoading(body, false);
      body.innerHTML =
        '<table class="el-descriptions__table el-descriptions--small"><tbody>' +
        '<tr><th class="el-descriptions__label">赛事</th><td>' + SL.esc(detail.eventName) + '</td><th class="el-descriptions__label">组别</th><td>' + SL.esc(detail.groupName) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">姓名 / 学号</th><td>' + SL.esc(detail.realName) + ' / ' + SL.esc(detail.studentNo) + '</td><th class="el-descriptions__label">参赛号</th><td>' + SL.esc(detail.bibNo) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">当前状态</th><td>' + SL.statusTag('registrationStatus', detail.status) + '</td><th class="el-descriptions__label">资格复核</th><td>' + SL.statusTag('recheckStatus', detail.recheckStatus) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">报名时间</th><td>' + SL.esc(SL.formatDateTime(detail.createTime)) + '</td><th class="el-descriptions__label">审核人</th><td>' + SL.esc(detail.reviewerName || '—') + '</td></tr>' +
        '<tr><th class="el-descriptions__label">审核时间</th><td>' + SL.esc(SL.formatDateTime(detail.reviewTime)) + '</td><th class="el-descriptions__label">驳回/复核说明</th><td>' + SL.esc(detail.rejectReason || detail.recheckReason || '—') + '</td></tr>' +
        cancelInfo +
        '</tbody></table>' +
        '<div class="el-divider"><span class="el-divider__text">状态变更时间线</span></div>' +
        timelineHtml(logs);
    } catch (e) {
      SL.setLoading(body, false);
      body.innerHTML = '<div class="el-empty"><div class="el-empty__description">加载失败</div></div>';
    }
  }

  async function approve(row) {
    try {
      const data = await SL.api.post('/admin/registrations/' + row.id + '/review', { pass: true });
      const recheck = data && data.recheck;
      let text = '审核通过';
      if (recheck) {
        text += recheck.passed === false ? '，但资格复核未通过' + (recheck.reason ? '：' + recheck.reason : '') : '，资格复核通过';
      }
      SL.toast(text, 'success');
      await listCtrl.load();
    } catch (e) {
      /* 统一提示 */
    }
  }

  function openReject(row) {
    const dlg = SL.openDialog({
      title: '驳回报名',
      width: '460px',
      html:
        '<form class="el-form" id="reject-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">驳回原因</label><div class="el-form-item__content"><textarea class="el-textarea__inner" name="remark" rows="3" placeholder="请填写驳回原因（必填）"></textarea></div></div></form>',
      footerHtml:
        '<button type="button" class="el-button" data-dialog-close>取消</button>' +
        '<button type="button" class="el-button el-button--danger" id="btn-reject-submit">确认驳回</button>'
    });
    const formEl = dlg.body.querySelector('#reject-form');
    dlg.footer.querySelector('#btn-reject-submit').addEventListener('click', async function () {
      const remark = String(SL.fieldValue(formEl, 'remark')).trim();
      if (!remark) {
        SL.toast('请填写驳回原因', 'warning');
        return;
      }
      try {
        await SL.api.post('/admin/registrations/' + row.id + '/review', { pass: false, remark: remark });
        SL.toast('已驳回该报名', 'success');
        dlg.close();
        await listCtrl.load();
      } catch (e) {
        /* 统一提示 */
      }
    });
  }

  async function approveCancel(row) {
    try {
      await SL.api.post('/admin/registrations/' + row.id + '/cancel-review', { pass: true });
      SL.toast('已同意取消报名，名额已释放', 'success');
      await listCtrl.load();
    } catch (e) {
      /* 统一提示 */
    }
  }

  function openRejectCancel(row) {
    const dlg = SL.openDialog({
      title: '驳回取消申请',
      width: '480px',
      html:
        '<form class="el-form" id="reject-cancel-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">驳回原因</label><div class="el-form-item__content"><textarea class="el-textarea__inner" name="remark" rows="3" placeholder="请填写驳回取消申请的原因（必填）"></textarea></div></div>' +
        '<p class="muted" style="margin:0 0 0 100px;font-size:12px">驳回后报名将恢复到申请取消前的状态。</p>' +
        '</form>',
      footerHtml:
        '<button type="button" class="el-button" data-dialog-close>取消</button>' +
        '<button type="button" class="el-button el-button--danger" id="btn-reject-cancel-submit">确认驳回</button>'
    });
    const formEl = dlg.body.querySelector('#reject-cancel-form');
    dlg.footer.querySelector('#btn-reject-cancel-submit').addEventListener('click', async function () {
      const remark = String(SL.fieldValue(formEl, 'remark')).trim();
      if (!remark) {
        SL.toast('请填写驳回取消申请的原因', 'warning');
        return;
      }
      try {
        await SL.api.post('/admin/registrations/' + row.id + '/cancel-review', { pass: false, remark: remark });
        SL.toast('已驳回取消申请，报名恢复原状态', 'success');
        dlg.close();
        await listCtrl.load();
      } catch (e) {
        /* 统一提示 */
      }
    });
  }

  async function handleRecheck() {
    const eventId = eventSel.value || listCtrl.state.query.eventId;
    if (!eventId) {
      SL.toast('请先选择要复核的赛事', 'warning');
      return;
    }
    if (rechecking) return;
    rechecking = true;
    refreshRecheckButton();
    try {
      const data = await SL.api.post('/admin/registrations/recheck', { eventId: Number(eventId) });
      const total = data && data.total != null ? Number(data.total) : 0;
      const passed = data && data.passed != null ? Number(data.passed) : 0;
      const failed = data && data.failed != null ? Number(data.failed) : 0;
      SL.toast('批量资格复核完成：共 ' + total + ' 条，通过 ' + passed + ' 条，不通过 ' + failed + ' 条',
        failed > 0 ? 'warning' : 'success');
      await listCtrl.load();
    } catch (e) {
      /* 统一提示 */
    } finally {
      rechecking = false;
      refreshRecheckButton();
    }
  }

  async function initList() {
    const query = (window.STARTLINE && window.STARTLINE.query) || {};
    listCtrl = SL.createList({
      initialQuery: { eventId: query.eventId || '', status: query.status || '', keyword: query.keyword || '' },
      fetcher: function (params) {
        return SL.api.get('/admin/registrations', SL.compactParams(params));
      },
      tableEl: tableEl,
      pagerEl: pagerEl,
      emptyText: '暂无报名记录',
      columns: [
        { label: '赛事', key: 'eventName' },
        { label: '姓名', key: 'realName', width: '100px' },
        { label: '学号', key: 'studentNo', width: '110px' },
        { label: '组别', key: 'groupName' },
        { label: '参赛号', key: 'bibNo', width: '90px' },
        { label: '报名状态', width: '120px', render: function (r) { return SL.statusTag('registrationStatus', r.status); } },
        { label: '复核结果', width: '120px', render: function (r) { return SL.statusTag('recheckStatus', r.recheckStatus); } },
        { label: '报名时间', width: '150px', render: function (r) { return SL.esc(SL.formatDateTime(r.createTime)); } },
        {
          label: '驳回/取消原因', width: '160px',
          render: function (r) {
            const reason = r.rejectReason || r.cancelReason;
            return reason ? SL.esc(reason) : '—';
          }
        },
        {
          label: '操作', width: '250px', fixed: 'right',
          render: function (r) {
            const status = Number(r.status);
            let html = '<button type="button" class="el-button el-button--small" data-detail="' + SL.esc(r.id) + '">详情</button>';
            if (status === 0) {
              html +=
                '<button type="button" class="el-button el-button--success el-button--small is-plain" data-approve="' + SL.esc(r.id) + '">通过</button>' +
                '<button type="button" class="el-button el-button--danger el-button--small is-plain" data-reject="' + SL.esc(r.id) + '">驳回</button>';
            } else if (status === 4) {
              html +=
                '<button type="button" class="el-button el-button--success el-button--small is-plain" data-cancel-approve="' + SL.esc(r.id) + '">同意取消</button>' +
                '<button type="button" class="el-button el-button--danger el-button--small is-plain" data-cancel-reject="' + SL.esc(r.id) + '">驳回取消</button>';
            } else {
              html += '<span class="muted">已处理</span>';
            }
            return html;
          }
        }
      ]
    });
  }

  tableEl.addEventListener('click', function (event) {
    const actionEl = event.target.closest('[data-detail],[data-approve],[data-reject],[data-cancel-approve],[data-cancel-reject]');
    if (!actionEl) return;
    const rowId = actionEl.getAttribute('data-detail') || actionEl.getAttribute('data-approve') ||
      actionEl.getAttribute('data-reject') || actionEl.getAttribute('data-cancel-approve') ||
      actionEl.getAttribute('data-cancel-reject');
    const row = listCtrl.state.rows.find(function (r) { return String(r.id) === String(rowId); });
    if (!row) return;
    if (actionEl.hasAttribute('data-detail')) openDetail(row);
    else if (actionEl.hasAttribute('data-approve')) {
      SL.confirmAction('确定通过该报名吗？通过后将自动执行资格复核。', function () { return approve(row); });
    } else if (actionEl.hasAttribute('data-reject')) openReject(row);
    else if (actionEl.hasAttribute('data-cancel-approve')) {
      SL.confirmAction('确定同意取消该报名吗？同意后将释放该组别名额。', function () { return approveCancel(row); });
    } else if (actionEl.hasAttribute('data-cancel-reject')) openRejectCancel(row);
  });

  eventSel.addEventListener('change', function () {
    refreshRecheckButton();
    if (!listCtrl) return;
    listCtrl.state.query.eventId = eventSel.value;
    listCtrl.search();
  });

  document.getElementById('btn-search').addEventListener('click', function () {
    listCtrl.state.query.eventId = eventSel.value;
    listCtrl.state.query.status = document.getElementById('q-status').value;
    listCtrl.state.query.keyword = document.getElementById('q-keyword').value.trim();
    listCtrl.search();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    eventSel.value = '';
    document.getElementById('q-status').value = '';
    document.getElementById('q-keyword').value = '';
    refreshRecheckButton();
    Object.assign(listCtrl.state.query, { eventId: '', status: '', keyword: '' });
    listCtrl.reset();
  });
  document.getElementById('q-keyword').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') document.getElementById('btn-search').click();
  });
  recheckBtn.addEventListener('click', handleRecheck);

  (async function init() {
    fillStatus();
    await loadEvents();
    await initList();
    refreshRecheckButton();
  })();
})();
