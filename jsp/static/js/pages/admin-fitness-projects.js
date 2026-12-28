(function () {
  const SL = window.SL;
  const projectTable = document.getElementById('project-table');
  const standardTable = document.getElementById('standard-table');
  const standardTitle = document.getElementById('standard-title');
  let projects = [];
  let standards = [];
  let selectedProjectId = null;
  let loading = false;
  let standardLoading = false;

  function selectedProject() {
    return projects.find(function (p) { return Number(p.id) === Number(selectedProjectId); }) || null;
  }

  function renderProjects() {
    SL.renderTable(projectTable, {
      loading: loading,
      emptyText: '暂无体测项目',
      rows: projects,
      columns: [
        { label: '项目名称', key: 'name' },
        { label: '单位', key: 'unit', width: '70px' },
        { label: '权重', key: 'weight', width: '70px' },
        {
          label: '操作', width: '160px', align: 'center',
          render: function (r) {
            const active = Number(selectedProjectId) === Number(r.id);
            return (
              '<button type="button" class="el-button el-button--small' + (active ? ' el-button--primary' : '') + '" data-pick="' + SL.esc(r.id) + '">标准</button>' +
              '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit-project="' + SL.esc(r.id) + '">编辑</button>'
            );
          }
        }
      ]
    });
    const project = selectedProject();
    standardTitle.textContent = '评分标准' + (project ? '（' + project.name + '）' : '');
  }

  function renderStandards() {
    SL.renderTable(standardTable, {
      loading: standardLoading,
      emptyText: '暂无评分标准',
      rows: standards,
      columns: [
        { label: '性别', width: '80px', render: function (r) { return Number(r.gender) === 2 ? '女' : '男'; } },
        { label: '阈值下限', key: 'thresholdMin', width: '110px' },
        { label: '阈值上限', key: 'thresholdMax', width: '110px' },
        { label: '得分', key: 'score', width: '90px' },
        {
          label: '操作', width: '90px', align: 'center',
          render: function (r) {
            return '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit-standard="' + SL.esc(r.id) + '">编辑</button>';
          }
        }
      ]
    });
  }

  async function loadProjects() {
    loading = true;
    renderProjects();
    try {
      projects = SL.toList(await SL.api.get('/admin/fitness/projects', {}));
      if (!selectedProjectId && projects.length) selectedProjectId = projects[0].id;
    } catch (e) {
      projects = [];
    } finally {
      loading = false;
      renderProjects();
    }
  }

  async function loadStandards() {
    if (!selectedProjectId) {
      standards = [];
      renderStandards();
      return;
    }
    standardLoading = true;
    renderStandards();
    try {
      standards = SL.toList(await SL.api.get('/admin/fitness/standards', { projectId: selectedProjectId }));
    } catch (e) {
      standards = [];
    } finally {
      standardLoading = false;
      renderStandards();
    }
  }

  function openProjectDialog(row) {
    const form = Object.assign({ id: null, name: '', unit: '秒', weight: 1 }, row || {});
    const units = ['秒', '厘米', '个', '次'];
    const dlg = SL.openDialog({
      title: form.id ? '编辑项目' : '新增项目',
      width: '460px',
      html:
        '<form class="el-form dialog-form" id="project-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">项目名称</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="name" placeholder="如：1000 米" value="' + SL.esc(form.name) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">单位</label><div class="el-form-item__content"><select class="el-select" name="unit" style="width:160px">' +
        units.map(function (u) { return '<option value="' + u + '"' + (form.unit === u ? ' selected' : '') + '>' + u + '</option>'; }).join('') +
        '</select></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:90px">权重</label><div class="el-form-item__content"><div class="el-input-number" data-step="0.1" data-precision="2"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="weight" min="0" step="0.1" value="' + SL.esc(form.weight) + '" /><button type="button" class="el-input-number__increase">+</button></div></div></div>' +
        '</form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--primary" id="btn-save-project">保存</button>'
    });
    const formEl = dlg.body.querySelector('#project-form');
    const validator = SL.bindForm(formEl, {
      name: [{ required: true, message: '请输入项目名称' }],
      unit: [{ required: true, message: '请选择单位' }]
    });
    dlg.footer.querySelector('#btn-save-project').addEventListener('click', async function () {
      if (!validator.validate()) return;
      try {
        await SL.api.post('/admin/fitness/projects/save', {
          id: form.id,
          name: SL.fieldValue(formEl, 'name'),
          unit: SL.fieldValue(formEl, 'unit'),
          weight: Number(SL.fieldValue(formEl, 'weight') || 0)
        });
        SL.toast(form.id ? '项目已更新' : '项目已创建', 'success');
        dlg.close();
        await loadProjects();
      } catch (e) { /* 统一提示 */ }
    });
  }

  function openStandardDialog(row) {
    const form = Object.assign({ id: null, gender: 1, thresholdMin: 0, thresholdMax: 0, score: 60 }, row || {});
    const num = function (name, value, step, extra) {
      return '<div class="el-input-number" data-step="' + step + '"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="' + name + '" value="' + SL.esc(value) + '" ' + (extra || '') + ' /><button type="button" class="el-input-number__increase">+</button></div>';
    };
    const dlg = SL.openDialog({
      title: form.id ? '编辑评分标准' : '新增评分标准',
      width: '460px',
      html:
        '<form class="el-form dialog-form" id="standard-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">性别</label><div class="el-form-item__content"><div class="el-radio-group">' +
        '<label class="el-radio"><input type="radio" name="gender" value="1"' + (Number(form.gender) !== 2 ? ' checked' : '') + ' /><span>男</span></label>' +
        '<label class="el-radio"><input type="radio" name="gender" value="2"' + (Number(form.gender) === 2 ? ' checked' : '') + ' /><span>女</span></label>' +
        '</div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:90px">阈值下限</label><div class="el-form-item__content">' + num('thresholdMin', form.thresholdMin, 1) + '</div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:90px">阈值上限</label><div class="el-form-item__content">' + num('thresholdMax', form.thresholdMax, 1) + '</div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">得分</label><div class="el-form-item__content">' + num('score', form.score, 1, 'min="0" max="100" step="1"') + '</div></div>' +
        '</form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--primary" id="btn-save-standard">保存</button>'
    });
    const formEl = dlg.body.querySelector('#standard-form');
    const validator = SL.bindForm(formEl, {
      gender: [{ required: true, message: '请选择性别' }],
      score: [{ required: true, message: '请输入得分' }]
    });
    dlg.footer.querySelector('#btn-save-standard').addEventListener('click', async function () {
      if (!validator.validate()) return;
      try {
        await SL.api.post('/admin/fitness/standards/save', {
          id: form.id,
          projectId: Number(selectedProjectId),
          gender: Number(SL.fieldValue(formEl, 'gender') || 1),
          thresholdMin: Number(SL.fieldValue(formEl, 'thresholdMin') || 0),
          thresholdMax: Number(SL.fieldValue(formEl, 'thresholdMax') || 0),
          score: Number(SL.fieldValue(formEl, 'score') || 0)
        });
        SL.toast(form.id ? '评分标准已更新' : '评分标准已创建', 'success');
        dlg.close();
        await loadStandards();
      } catch (e) { /* 统一提示 */ }
    });
  }

  projectTable.addEventListener('click', function (event) {
    const pick = event.target.closest('[data-pick]');
    if (pick) {
      selectedProjectId = pick.getAttribute('data-pick');
      renderProjects();
      loadStandards();
      return;
    }
    const edit = event.target.closest('[data-edit-project]');
    if (edit) {
      const row = projects.find(function (p) { return String(p.id) === edit.getAttribute('data-edit-project'); });
      if (row) openProjectDialog(row);
    }
  });
  standardTable.addEventListener('click', function (event) {
    const edit = event.target.closest('[data-edit-standard]');
    if (!edit) return;
    const row = standards.find(function (s) { return String(s.id) === edit.getAttribute('data-edit-standard'); });
    if (row) openStandardDialog(row);
  });
  document.getElementById('btn-project-create').addEventListener('click', function () { openProjectDialog(null); });
  document.getElementById('btn-standard-create').addEventListener('click', function () {
    if (!selectedProjectId) {
      SL.toast('请先选择体测项目', 'warning');
      return;
    }
    openStandardDialog(null);
  });
  document.getElementById('btn-recalc').addEventListener('click', function () {
    if (!selectedProjectId) {
      SL.toast('请先选择体测项目', 'warning');
      return;
    }
    SL.confirmAction('将按当前评分标准对全部有效成绩执行重算，确定继续吗？', async function () {
      await SL.api.post('/admin/fitness/records/recalculate', { projectId: Number(selectedProjectId) });
      SL.toast('已按评分标准触发全量重算', 'success');
      await loadStandards();
    });
  });

  (async function init() {
    await loadProjects();
    await loadStandards();
  })();
})();
