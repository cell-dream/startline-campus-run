(function () {
  const SL = window.SL;
  const projectSel = document.getElementById('project-select');
  const termInput = document.getElementById('term-input');
  const singleForm = document.getElementById('single-form');
  const tableEl = document.getElementById('fitness-record-table');
  const pagerEl = document.getElementById('fitness-record-pager');
  let listCtrl = null;
  let ready = false;
  let submitting = false;

  async function loadProjects() {
    try {
      const rows = SL.toList(await SL.api.get('/admin/fitness/projects', {}));
      projectSel.innerHTML =
        '<option value="">选择体测项目</option>' +
        rows
          .map(function (item) {
            return '<option value="' + SL.esc(item.id) + '">' + SL.esc(item.name + (item.unit ? '（' + item.unit + '）' : '')) + '</option>';
          })
          .join('');
      if (rows.length) projectSel.value = String(rows[0].id);
    } catch (e) {
      projectSel.innerHTML = '<option value="">选择体测项目</option>';
    }
  }

  const validator = SL.bindForm(singleForm, {
    studentId: [{ required: true, message: '请输入学生 ID' }],
    rawValue: [{ required: true, message: '请输入原始成绩' }]
  });

  async function submitSingle() {
    if (submitting) return;
    if (!validator.validate()) return;
    if (!projectSel.value) {
      SL.toast('请先选择体测项目', 'warning');
      return;
    }
    submitting = true;
    try {
      const data = await SL.api.post('/admin/fitness/records', {
        userId: Number(SL.fieldValue(singleForm, 'studentId')),
        projectId: Number(projectSel.value),
        term: termInput.value.trim(),
        rawValue: Number(SL.fieldValue(singleForm, 'rawValue'))
      });
      document.getElementById('single-result').innerHTML =
        '<div class="el-alert el-alert--success"><span>录入成功：得分 ' + SL.esc(data && data.score !== undefined && data.score !== null ? data.score : '—') +
        '，等级 ' + SL.esc((data && data.grade) || '—') + '，' + (data && data.pass ? '合格' : '需补测') + '</span></div>';
      SL.toast('体测成绩已录入', 'success');
      singleForm.querySelector('[name="rawValue"]').value = '';
      await listCtrl.load();
    } catch (e) { /* 统一提示 */ } finally {
      submitting = false;
    }
  }

  function openImport() {
    if (!projectSel.value) {
      SL.toast('请先选择体测项目', 'warning');
      return;
    }
    SL.openImportDialog({
      title: '批量导入体测成绩',
      tip: '按当前项目与学期导入 .xlsx（≤ 5MB），每 500 行一个事务，逐行返回成功 / 失败原因',
      submitImport: function (file) {
        const fd = new FormData();
        fd.append('file', file);
        fd.append('projectId', String(projectSel.value));
        fd.append('term', termInput.value.trim());
        return SL.api.post('/admin/fitness/records/import', fd);
      },
      onImported: function () { listCtrl.load(); }
    });
  }

  function initList() {
    listCtrl = SL.createList({
      initialQuery: { keyword: '' },
      immediate: false,
      fetcher: function (params) {
        return SL.api.get('/admin/fitness/records', SL.compactParams({
          keyword: params.keyword,
          page: params.page,
          size: params.size,
          projectId: projectSel.value,
          term: termInput.value.trim()
        }));
      },
      tableEl: tableEl,
      pagerEl: pagerEl,
      emptyText: '暂无体测成绩',
      columns: [
        { label: '学号', key: 'studentNo', width: '120px' },
        { label: '姓名', key: 'realName', width: '100px' },
        { label: '项目', render: function (r) { return SL.esc(r.projectName || r.itemName || '—'); } },
        { label: '原始值', width: '110px', align: 'right', render: function (r) { return SL.esc((r.rawValue !== undefined && r.rawValue !== null ? r.rawValue : r.value !== undefined && r.value !== null ? r.value : '—') + (r.unit || '')); } },
        { label: '得分', key: 'score', width: '80px', align: 'right' },
        { label: '等级', key: 'grade', width: '90px' },
        { label: '状态', width: '100px', render: function (r) { return SL.statusTag('fitnessRecordStatus', r.status); } },
        { label: '批次', key: 'batchNo', width: '130px' },
        { label: '测试日期', key: 'testDate', width: '110px' }
      ]
    });
  }

  projectSel.addEventListener('change', function () { if (ready) listCtrl.search(); });
  termInput.addEventListener('change', function () { if (ready) listCtrl.search(); });
  document.getElementById('btn-query').addEventListener('click', function () { if (ready) listCtrl.search(); });
  document.getElementById('btn-search').addEventListener('click', function () {
    listCtrl.state.query.keyword = document.getElementById('q-keyword').value.trim();
    listCtrl.search();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    document.getElementById('q-keyword').value = '';
    listCtrl.state.query.keyword = '';
    listCtrl.reset();
  });
  document.getElementById('q-keyword').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') document.getElementById('btn-search').click();
  });
  document.getElementById('btn-submit-single').addEventListener('click', submitSingle);
  document.getElementById('btn-import').addEventListener('click', openImport);

  (async function init() {
    await loadProjects();
    initList();
    ready = true;
    await listCtrl.load();
  })();
})();
