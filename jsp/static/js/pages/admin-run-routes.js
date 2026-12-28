(function () {
  const SL = window.SL;
  const routeTable = document.getElementById('route-table');
  const checkpointTable = document.getElementById('checkpoint-table');
  const checkpointTitle = document.getElementById('checkpoint-title');
  let routes = [];
  let selectedRouteId = null;
  let loading = false;

  function selectedRoute() {
    return routes.find(function (r) { return Number(r.id) === Number(selectedRouteId); }) || null;
  }

  function checkpoints() {
    const route = selectedRoute();
    if (!route) return [];
    const list = route.checkpoints || route.checkpointList || [];
    return Array.isArray(list)
      ? list.slice().sort(function (a, b) { return Number(a.seq) - Number(b.seq); })
      : [];
  }

  function render() {
    SL.renderTable(routeTable, {
      loading: loading,
      emptyText: '暂无路线',
      rows: routes,
      columns: [
        { label: '路线名称', key: 'name' },
        { label: '里程(km)', width: '100px', align: 'right', render: function (r) { return (Number(r.distanceM || 0) / 1000).toFixed(2); } },
        { label: '状态', width: '90px', render: function (r) { return SL.statusTag('routeStatus', r.status); } },
        {
          label: '操作', width: '160px', align: 'center',
          render: function (r) {
            const active = Number(selectedRouteId) === Number(r.id);
            return (
              '<button type="button" class="el-button el-button--small' + (active ? ' el-button--primary' : '') + '" data-pick="' + SL.esc(r.id) + '">打卡点</button>' +
              '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit-route="' + SL.esc(r.id) + '">编辑</button>'
            );
          }
        }
      ]
    });
    const route = selectedRoute();
    checkpointTitle.textContent = '打卡点' + (route ? '（' + route.name + '）' : '');
    SL.renderTable(checkpointTable, {
      emptyText: '该路线暂无打卡点',
      rows: checkpoints(),
      columns: [
        { label: '顺序', key: 'seq', width: '70px', align: 'center' },
        { label: '名称', key: 'name' },
        { label: '经度', key: 'longitude', width: '110px' },
        { label: '纬度', key: 'latitude', width: '110px' },
        {
          label: '操作', width: '90px', align: 'center',
          render: function (r) {
            return '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit-cp="' + SL.esc(r.id) + '">编辑</button>';
          }
        }
      ]
    });
  }

  async function loadRoutes() {
    loading = true;
    render();
    try {
      routes = SL.toList(await SL.api.get('/admin/run/routes', {}));
      if (!selectedRouteId && routes.length > 0) selectedRouteId = routes[0].id;
    } catch (e) {
      routes = [];
    } finally {
      loading = false;
      render();
    }
  }

  function openRouteDialog(row) {
    const form = Object.assign({ id: null, name: '', distanceM: 2000, status: 1 }, row || {});
    const dlg = SL.openDialog({
      title: form.id ? '编辑路线' : '新增路线',
      width: '460px',
      html:
        '<form class="el-form dialog-form" id="route-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">路线名称</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="name" placeholder="如：校园环线" value="' + SL.esc(form.name) + '" /></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">里程(米)</label><div class="el-form-item__content"><div class="el-input-number" data-step="500"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="distanceM" min="0" step="500" value="' + SL.esc(form.distanceM) + '" /><button type="button" class="el-input-number__increase">+</button></div></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">启用状态</label><div class="el-form-item__content"><label class="el-switch"><input type="checkbox" name="status"' + (Number(form.status) === 1 ? ' checked' : '') + ' /><span class="el-switch__core"></span></label></div></div>' +
        '</form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--primary" id="btn-save-route">保存</button>'
    });
    const formEl = dlg.body.querySelector('#route-form');
    const validator = SL.bindForm(formEl, { name: [{ required: true, message: '请输入路线名称' }] });
    dlg.footer.querySelector('#btn-save-route').addEventListener('click', async function () {
      if (!validator.validate()) return;
      try {
        await SL.api.post('/admin/run/routes/save', {
          id: form.id,
          name: SL.fieldValue(formEl, 'name'),
          distanceM: Number(SL.fieldValue(formEl, 'distanceM') || 0),
          status: formEl.querySelector('[name="status"]').checked ? 1 : 0
        });
        SL.toast(form.id ? '路线已更新' : '路线已创建', 'success');
        dlg.close();
        await loadRoutes();
      } catch (e) { /* 统一提示 */ }
    });
  }

  function openCheckpointDialog(row) {
    const list = checkpoints();
    const nextSeq = list.length ? Math.max.apply(null, list.map(function (c) { return Number(c.seq) || 0; })) + 1 : 1;
    const form = Object.assign({ id: null, seq: nextSeq, name: '', longitude: null, latitude: null }, row || {});
    const numBox = function (name, value, step, extra) {
      return '<div class="el-input-number" style="width:100%" data-step="' + step + '"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="' + name + '" value="' + (value === null || value === undefined ? '' : SL.esc(value)) + '" ' + extra + ' /><button type="button" class="el-input-number__increase">+</button></div>';
    };
    const dlg = SL.openDialog({
      title: form.id ? '编辑打卡点' : '新增打卡点',
      width: '480px',
      html:
        '<form class="el-form dialog-form" id="cp-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">顺序号</label><div class="el-form-item__content"><div class="el-input-number" data-step="1"><button type="button" class="el-input-number__decrease">-</button><input type="number" name="seq" min="1" value="' + SL.esc(form.seq) + '" /><button type="button" class="el-input-number__increase">+</button></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">名称</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="name" placeholder="打卡点名称" value="' + SL.esc(form.name) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">经度</label><div class="el-form-item__content">' + numBox('longitude', form.longitude, 0.0001, 'min="-180" max="180" step="0.0001"') + '</div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:90px">纬度</label><div class="el-form-item__content">' + numBox('latitude', form.latitude, 0.0001, 'min="-90" max="90" step="0.0001"') + '</div></div>' +
        '</form>',
      footerHtml: '<button type="button" class="el-button" data-dialog-close>取消</button><button type="button" class="el-button el-button--primary" id="btn-save-cp">保存</button>'
    });
    const formEl = dlg.body.querySelector('#cp-form');
    const validator = SL.bindForm(formEl, {
      name: [{ required: true, message: '请输入打卡点名称' }],
      seq: [{ required: true, message: '请输入顺序号' }],
      longitude: [
        { required: true, message: '请输入经度' },
        { validator: function (v) { return SL.isLongitude(v) ? '' : '经度范围 -180 ~ 180'; } }
      ],
      latitude: [
        { required: true, message: '请输入纬度' },
        { validator: function (v) { return SL.isLatitude(v) ? '' : '纬度范围 -90 ~ 90'; } }
      ]
    });
    dlg.footer.querySelector('#btn-save-cp').addEventListener('click', async function () {
      if (!validator.validate()) return;
      try {
        await SL.api.post('/admin/run/checkpoints/save', {
          id: form.id,
          routeId: Number(selectedRouteId),
          seq: Number(SL.fieldValue(formEl, 'seq') || 1),
          name: SL.fieldValue(formEl, 'name'),
          longitude: Number(SL.fieldValue(formEl, 'longitude')),
          latitude: Number(SL.fieldValue(formEl, 'latitude'))
        });
        SL.toast(form.id ? '打卡点已更新' : '打卡点已创建', 'success');
        dlg.close();
        await loadRoutes();
      } catch (e) { /* 统一提示 */ }
    });
  }

  routeTable.addEventListener('click', function (event) {
    const pick = event.target.closest('[data-pick]');
    if (pick) {
      selectedRouteId = pick.getAttribute('data-pick');
      render();
      return;
    }
    const edit = event.target.closest('[data-edit-route]');
    if (edit) {
      const row = routes.find(function (r) { return String(r.id) === edit.getAttribute('data-edit-route'); });
      if (row) openRouteDialog(row);
    }
  });
  checkpointTable.addEventListener('click', function (event) {
    const edit = event.target.closest('[data-edit-cp]');
    if (!edit) return;
    const row = checkpoints().find(function (c) { return String(c.id) === edit.getAttribute('data-edit-cp'); });
    if (row) openCheckpointDialog(row);
  });
  document.getElementById('btn-route-create').addEventListener('click', function () { openRouteDialog(null); });
  document.getElementById('btn-checkpoint-create').addEventListener('click', function () {
    if (!selectedRouteId) {
      SL.toast('请先选择路线', 'warning');
      return;
    }
    openCheckpointDialog(null);
  });

  loadRoutes();
})();
