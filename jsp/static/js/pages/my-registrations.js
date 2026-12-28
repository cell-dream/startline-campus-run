(function () {
  const SL = window.SL;
  const tableEl = document.getElementById('my-table');
  const pagerEl = document.getElementById('my-pager');
  const totalEl = document.getElementById('total-count');
  let listCtrl = null;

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
        [SL.api.get('/registrations/' + row.id)].concat(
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
      SL.setLoading(body, false);
      body.innerHTML =
        '<table class="el-descriptions__table el-descriptions--small">' +
        '<tbody>' +
        '<tr><th class="el-descriptions__label">赛事</th><td>' + SL.esc(detail.eventName) + '</td><th class="el-descriptions__label">组别</th><td>' + SL.esc(detail.groupName) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">参赛号</th><td>' + SL.esc(detail.bibNo) + '</td><th class="el-descriptions__label">当前状态</th><td>' + SL.statusTag('registrationStatus', detail.status) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">资格复核</th><td>' + SL.statusTag('recheckStatus', detail.recheckStatus) + '</td><th class="el-descriptions__label">报名时间</th><td>' + SL.esc(SL.formatDateTime(detail.createTime)) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">审核人</th><td>' + SL.esc(detail.reviewerName || '—') + '</td><th class="el-descriptions__label">审核时间</th><td>' + SL.esc(SL.formatDateTime(detail.reviewTime)) + '</td></tr>' +
        '<tr><th class="el-descriptions__label">驳回/复核说明</th><td colspan="3">' + SL.esc(detail.rejectReason || detail.recheckReason || '—') + '</td></tr>' +
        '</tbody></table>' +
        '<div class="el-divider"><span class="el-divider__text">状态变更时间线</span></div>' +
        timelineHtml(logs);
    } catch (e) {
      SL.setLoading(body, false);
      body.innerHTML = '<div class="el-empty"><div class="el-empty__description">加载失败</div></div>';
    }
  }

  function fillStatusOptions() {
    const sel = document.getElementById('q-status');
    SL.statusOptions('registrationStatus').forEach(function (item) {
      const opt = document.createElement('option');
      opt.value = item.value;
      opt.textContent = item.label;
      sel.appendChild(opt);
    });
  }

  fillStatusOptions();

  listCtrl = SL.createList({
    initialQuery: { keyword: '', status: '' },
    fetcher: function (params) {
      return SL.api.get('/registrations/my', SL.compactParams(params));
    },
    tableEl: tableEl,
    pagerEl: pagerEl,
    emptyText: '暂无报名记录',
    columns: [
      { label: '赛事', key: 'eventName' },
      { label: '组别', key: 'groupName' },
      { label: '参赛号', key: 'bibNo', width: '100px' },
      { label: '报名状态', width: '110px', render: function (r) { return SL.statusTag('registrationStatus', r.status); } },
      { label: '复核结果', width: '110px', render: function (r) { return SL.statusTag('recheckStatus', r.recheckStatus); } },
      { label: '报名时间', width: '150px', render: function (r) { return SL.esc(SL.formatDateTime(r.createTime)); } },
      { label: '驳回原因', key: 'rejectReason' },
      {
        label: '操作', width: '190px', align: 'center',
        render: function (r) {
          const canCancel = Number(r.status) === 0 || Number(r.status) === 1;
          return (
            '<button type="button" class="el-button el-button--small" data-detail="' + SL.esc(r.id) + '">详情</button>' +
            (canCancel
              ? '<button type="button" class="el-button el-button--danger el-button--small is-plain" data-cancel="' + SL.esc(r.id) + '">取消报名</button>'
              : '<span class="muted">—</span>')
          );
        }
      }
    ],
    onLoaded: function (rows) {
      totalEl.textContent = listCtrl ? listCtrl.state.total : rows.length;
    }
  });

  tableEl.addEventListener('click', function (event) {
    const detailBtn = event.target.closest('[data-detail]');
    if (detailBtn) {
      const row = listCtrl.state.rows.find(function (r) { return String(r.id) === detailBtn.getAttribute('data-detail'); });
      if (row) openDetail(row);
      return;
    }
    const cancelBtn = event.target.closest('[data-cancel]');
    if (cancelBtn) {
      const id = cancelBtn.getAttribute('data-cancel');
      SL.confirmAction('确定取消该报名吗？取消后名额将被释放。', async function () {
        await SL.api.post('/registrations/' + id + '/cancel', {});
        SL.toast('报名已取消', 'success');
        await listCtrl.load();
      });
    }
  });

  document.getElementById('btn-search').addEventListener('click', function () {
    listCtrl.state.query.keyword = document.getElementById('q-keyword').value.trim();
    listCtrl.state.query.status = document.getElementById('q-status').value;
    listCtrl.search();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    document.getElementById('q-keyword').value = '';
    document.getElementById('q-status').value = '';
    Object.assign(listCtrl.state.query, { keyword: '', status: '' });
    listCtrl.reset();
  });
  document.getElementById('q-keyword').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') document.getElementById('btn-search').click();
  });
})();
