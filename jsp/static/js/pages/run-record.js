(function () {
  const SL = window.SL;
  const taskCards = document.getElementById('task-cards');
  const taskEmpty = document.getElementById('task-empty');
  const taskSel = document.getElementById('run-task');
  const routeSel = document.getElementById('run-route');
  const checkpointBox = document.getElementById('checkpoint-box');
  const recordTable = document.getElementById('run-record-table');
  const formEl = document.getElementById('run-form');
  let tasks = [];
  let routes = [];
  let records = [];
  let loadingTasks = false;
  let loadingRecords = false;
  let submitting = false;

  function taskList(data) {
    if (Array.isArray(data)) return data;
    if (Array.isArray(data && data.list)) return data.list;
    if (Array.isArray(data && data.tasks)) return data.tasks;
    return [];
  }
  function routeList(data) {
    if (Array.isArray(data)) return data;
    if (Array.isArray(data && data.list)) return data.list;
    if (Array.isArray(data && data.routes)) return data.routes;
    return [];
  }
  function completedOf(task) {
    const v = SL.pickValue(task, ['completedTimes', 'completedCount', 'approvedCount', 'finishedTimes', 'finishedCount', 'validCount']);
    return Number(v === undefined ? 0 : v);
  }
  function requiredOf(task) {
    return Number(SL.pickValue(task, ['requiredTimes', 'requiredCount', 'requireTimes']) || 0);
  }
  function progressOf(task) {
    const required = requiredOf(task);
    if (required <= 0) return 0;
    return Math.min(100, Math.round((completedOf(task) / required) * 100));
  }
  function selectedRoute() {
    return routes.find(function (r) { return Number(r.id) === Number(routeSel.value); }) || null;
  }
  function routeCheckpoints() {
    const route = selectedRoute();
    if (!route) return [];
    const list = route.checkpoints || route.checkpointList || [];
    return Array.isArray(list) ? list.slice().sort(function (a, b) { return Number(a.seq) - Number(b.seq); }) : [];
  }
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

  function renderTasks() {
    taskCards.innerHTML = tasks
      .map(function (task) {
        const p = progressOf(task);
        return (
          '<div class="fitness-card">' +
          '<div class="fitness-card__name">' + SL.esc(task.name || task.term || '跑步任务') + '</div>' +
          '<div class="fitness-card__row"><span>已完成 ' + completedOf(task) + ' / ' + requiredOf(task) + ' 次</span><span>' + p + '%</span></div>' +
          '<div class="el-progress"><div class="el-progress__bar"><div class="el-progress__inner" style="width:' + p + '%"></div></div></div>' +
          '<div class="fitness-card__row"><span>有效期</span><span>' + SL.esc((task.startDate || '—') + ' ~ ' + (task.endDate || '—')) + '</span></div>' +
          '</div>'
        );
      })
      .join('');
    taskEmpty.hidden = tasks.length > 0;
    const current = taskSel.value;
    taskSel.innerHTML =
      '<option value="">请选择任务</option>' +
      tasks
        .map(function (task) {
          return '<option value="' + SL.esc(task.id) + '">' + SL.esc(task.name || task.term || '任务 #' + task.id) + '</option>';
        })
        .join('');
    taskSel.value = current || (tasks.length ? String(tasks[0].id) : '');
  }

  function renderCheckpoints() {
    const list = routeCheckpoints();
    if (!list.length) {
      checkpointBox.innerHTML = '<span class="muted">请先选择包含打卡点的路线</span>';
      return;
    }
    checkpointBox.innerHTML =
      '<div class="el-checkbox-group">' +
      list
        .map(function (item) {
          return '<label class="el-checkbox"><input type="checkbox" name="checkpointIds" value="' + SL.esc(item.id) + '" checked /><span>' + SL.esc(item.seq) + '. ' + SL.esc(item.name) + '</span></label>';
        })
        .join('') +
      '</div>';
  }

  function renderRecords() {
    SL.renderTable(recordTable, {
      loading: loadingRecords,
      emptyText: '暂无跑步记录',
      rows: records,
      columns: [
        { label: '日期', width: '130px', render: function (r) { return SL.esc(r.runDate || SL.formatDateTime(r.startTime)); } },
        { label: '里程', width: '100px', align: 'right', render: function (r) { return SL.esc(distanceText(r)); } },
        { label: '时长', width: '110px', align: 'right', render: function (r) { return SL.esc(durationText(r)); } },
        { label: '配速', width: '100px', align: 'right', render: function (r) { return SL.esc(SL.formatPace(r.avgPaceS !== undefined && r.avgPaceS !== null ? r.avgPaceS : r.paceSeconds)); } },
        { label: '状态', width: '120px', render: function (r) { return SL.statusTag('runRecordStatus', r.status); } },
        { label: '异常类型', width: '110px', render: function (r) { return SL.statusTag('anomalyType', r.anomalyType === null || r.anomalyType === undefined ? 0 : r.anomalyType); } },
        { label: '说明', render: function (r) { return SL.esc(r.rejectReason || r.remark || r.anomalyDetail || '—'); } }
      ]
    });
  }

  async function loadTasks() {
    loadingTasks = true;
    SL.setLoading(taskCards, true);
    try {
      tasks = taskList(await SL.api.get('/run/tasks', {}));
    } catch (e) {
      tasks = [];
    } finally {
      loadingTasks = false;
      SL.setLoading(taskCards, false);
      renderTasks();
    }
  }

  async function loadRoutes() {
    try {
      routes = routeList(await SL.api.get('/run/routes', {}));
    } catch (e) {
      routes = [];
    }
    const current = routeSel.value;
    routeSel.innerHTML =
      '<option value="">请选择路线</option>' +
      routes
        .map(function (r) {
          return '<option value="' + SL.esc(r.id) + '">' + SL.esc(r.name) + '</option>';
        })
        .join('');
    routeSel.value = current;
    renderCheckpoints();
  }

  async function loadRecords() {
    loadingRecords = true;
    renderRecords();
    try {
      records = SL.toList(await SL.api.get('/run/records/my', { page: 1, size: 20 }));
    } catch (e) {
      records = [];
    } finally {
      loadingRecords = false;
      renderRecords();
    }
  }

  routeSel.addEventListener('change', renderCheckpoints);

  async function submit() {
    if (submitting) return;
    const taskId = taskSel.value;
    const routeId = routeSel.value;
    const startTime = SL.fieldValue(formEl, 'startTime');
    const endTime = SL.fieldValue(formEl, 'endTime');
    if (!taskId) {
      SL.toast('请选择跑步任务', 'warning');
      return;
    }
    if (!routeId) {
      SL.toast('请选择跑步路线', 'warning');
      return;
    }
    if (!startTime || !endTime) {
      SL.toast('请选择开始时间与结束时间', 'warning');
      return;
    }
    if (new Date(endTime).getTime() <= new Date(startTime).getTime()) {
      SL.toast('结束时间必须晚于开始时间', 'warning');
      return;
    }
    const checkpointIds = Array.prototype.slice
      .call(checkpointBox.querySelectorAll('input[name="checkpointIds"]:checked'))
      .map(function (el) { return Number(el.value); });
    if (!checkpointIds.length) {
      SL.toast('请至少勾选一个打卡点', 'warning');
      return;
    }
    submitting = true;
    SL.setLoading(document.getElementById('btn-submit-run'), true);
    try {
      const data = await SL.api.post('/run/records', {
        taskId: Number(taskId),
        routeId: Number(routeId),
        startTime: startTime,
        endTime: endTime,
        distanceM: Math.round(Number(SL.fieldValue(formEl, 'distanceKm') || 0) * 1000),
        checkpointIds: checkpointIds
      });
      if (Number(data && data.status) === 3) {
        SL.toast('记录已提交，但检测到异常，等待管理员处理', 'warning');
      } else {
        SL.toast('记录已提交，等待审核', 'success');
      }
      formEl.querySelector('[name="startTime"]').value = '';
      formEl.querySelector('[name="endTime"]').value = '';
      formEl.querySelector('[name="distanceKm"]').value = '2';
      renderCheckpoints();
      await Promise.all([loadTasks(), loadRecords()]);
    } catch (e) {
      /* 统一提示 */
    } finally {
      submitting = false;
      SL.setLoading(document.getElementById('btn-submit-run'), false);
    }
  }

  document.getElementById('btn-submit-run').addEventListener('click', submit);
  (async function init() {
    await Promise.all([loadTasks(), loadRoutes(), loadRecords()]);
  })();
})();
