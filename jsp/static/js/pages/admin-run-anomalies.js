(function () {
  const SL = window.SL;
  const tableEl = document.getElementById('anomaly-table');
  const pagerEl = document.getElementById('anomaly-pager');
  let listCtrl = null;

  function anomalyId(row) {
    return row.anomalyId !== undefined && row.anomalyId !== null ? row.anomalyId : row.id;
  }
  function anomalyTypeOf(row) {
    return row.anomalyType !== undefined && row.anomalyType !== null ? row.anomalyType : row.type;
  }
  function handleStatusOf(row) {
    return row.handleStatus !== undefined && row.handleStatus !== null ? row.handleStatus : row.status;
  }
  function distanceText(row) {
    if (row.distanceKm !== null && row.distanceKm !== undefined) return Number(row.distanceKm).toFixed(2) + ' km';
    if (row.distanceM !== null && row.distanceM !== undefined) return (Number(row.distanceM) / 1000).toFixed(2) + ' km';
    return '—';
  }

  function fillOptions(id, type) {
    const el = document.getElementById(id);
    SL.statusOptions(type).forEach(function (item) {
      const opt = document.createElement('option');
      opt.value = item.value;
      opt.textContent = item.label;
      el.appendChild(opt);
    });
  }
  fillOptions('q-type', 'anomalyType');
  fillOptions('q-status', 'anomalyHandleStatus');

  async function handleRow(row, status) {
    await SL.api.post('/admin/run/anomalies/' + anomalyId(row) + '/handle', { status: status });
    SL.toast(status === 1 ? '已判定无效' : '已恢复待审核', 'success');
    await listCtrl.load();
  }

  listCtrl = SL.createList({
    initialQuery: { type: '', status: '' },
    fetcher: function (params) {
      return SL.api.get('/admin/run/anomalies', SL.compactParams(params));
    },
    tableEl: tableEl,
    pagerEl: pagerEl,
    emptyText: '暂无异常记录',
    columns: [
      { label: '学生', key: 'realName', width: '100px' },
      { label: '学号', key: 'studentNo', width: '110px' },
      { label: '记录日期', width: '120px', render: function (r) { return SL.esc(r.runDate || SL.formatDateTime(r.startTime)); } },
      { label: '里程', width: '100px', align: 'right', render: function (r) { return SL.esc(distanceText(r)); } },
      { label: '配速', width: '100px', align: 'right', render: function (r) { return SL.esc(SL.formatPace(r.avgPaceS !== undefined && r.avgPaceS !== null ? r.avgPaceS : r.paceSeconds)); } },
      { label: '异常类型', width: '120px', render: function (r) { return SL.statusTag('anomalyType', anomalyTypeOf(r)); } },
      { label: '处理状态', width: '130px', render: function (r) { return SL.statusTag('anomalyHandleStatus', handleStatusOf(r)); } },
      { label: '异常说明', render: function (r) { return SL.esc(r.detail || r.remark || '—'); } },
      {
        label: '操作', width: '170px', align: 'center', fixed: 'right',
        render: function (r) {
          const hs = Number(handleStatusOf(r));
          if (hs === 0) {
            return '<button type="button" class="el-button el-button--danger el-button--small is-plain" data-invalid="' + SL.esc(r.id) + '">判定无效</button>';
          }
          if (hs === 1) {
            return '<button type="button" class="el-button el-button--success el-button--small is-plain" data-restore="' + SL.esc(r.id) + '">恢复待审核</button>';
          }
          return '<span class="muted">已恢复</span>';
        }
      }
    ]
  });

  tableEl.addEventListener('click', function (event) {
    const invalidBtn = event.target.closest('[data-invalid]');
    if (invalidBtn) {
      const row = listCtrl.state.rows.find(function (r) { return String(r.id) === invalidBtn.getAttribute('data-invalid'); });
      if (row) SL.confirmAction('确定判定该记录无效吗？判定后不计入完成进度。', function () { return handleRow(row, 1); });
      return;
    }
    const restoreBtn = event.target.closest('[data-restore]');
    if (restoreBtn) {
      const row = listCtrl.state.rows.find(function (r) { return String(r.id) === restoreBtn.getAttribute('data-restore'); });
      if (row) handleRow(row, 2).catch(function () {});
    }
  });

  document.getElementById('btn-search').addEventListener('click', function () {
    listCtrl.state.query.type = document.getElementById('q-type').value;
    listCtrl.state.query.status = document.getElementById('q-status').value;
    listCtrl.search();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    document.getElementById('q-type').value = '';
    document.getElementById('q-status').value = '';
    Object.assign(listCtrl.state.query, { type: '', status: '' });
    listCtrl.reset();
  });
})();
