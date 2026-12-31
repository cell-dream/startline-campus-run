(function () {
  const SL = window.SL;
  const tableEl = document.getElementById('event-table');
  const pagerEl = document.getElementById('event-pager');
  let listCtrl = null;

  function fillSelect(id, options) {
    const el = document.getElementById(id);
    options.forEach(function (item) {
      const opt = document.createElement('option');
      opt.value = item.value;
      opt.textContent = item.label;
      el.appendChild(opt);
    });
  }
  fillSelect('q-type', SL.statusOptions('eventType'));
  fillSelect('q-status', SL.statusOptions('eventStatus'));

  function toLocalInput(value) {
    if (!value) return '';
    return String(value).replace(' ', 'T').slice(0, 19);
  }

  function todayText() {
    const now = new Date();
    const y = now.getFullYear();
    const m = String(now.getMonth() + 1).padStart(2, '0');
    const d = String(now.getDate()).padStart(2, '0');
    return y + '-' + m + '-' + d;
  }

  function openEditor(row) {
    const form = Object.assign(
      { id: null, name: '', type: 1, location: '', eventDate: '', signStart: '', signEnd: '', description: '', cover: '' },
      row || {}
    );
    const today = todayText();
    const dlg = SL.openDialog({
      title: form.id ? '编辑赛事' : '新建赛事',
      width: '560px',
      html:
        '<form class="el-form dialog-form" id="event-form">' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">赛事名称</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="name" placeholder="请输入赛事名称" value="' + SL.esc(form.name) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">赛事类型</label><div class="el-form-item__content"><div class="el-radio-group">' +
        [[1, '路跑'], [2, '运动会'], [3, '阳光长跑'], [4, '体测']].map(function (item) {
          return '<label class="el-radio"><input type="radio" name="type" value="' + item[0] + '"' + (Number(form.type) === item[0] ? ' checked' : '') + ' /><span>' + item[1] + '</span></label>';
        }).join('') +
        '</div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">比赛地点</label><div class="el-form-item__content"><div class="el-input"><input class="el-input__inner" name="location" placeholder="请输入比赛地点" value="' + SL.esc(form.location) + '" /></div></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">比赛日期</label><div class="el-form-item__content"><input class="el-input__inner" type="date" name="eventDate" value="' + SL.esc(String(form.eventDate || '').slice(0, 10)) + '" /></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">报名开始</label><div class="el-form-item__content"><input class="el-input__inner" type="datetime-local" step="1" name="signStart" value="' + SL.esc(toLocalInput(form.signStart)) + '" /></div></div>' +
        '<div class="el-form-item is-required"><label class="el-form-item__label" style="width:100px">报名截止</label><div class="el-form-item__content"><input class="el-input__inner" type="datetime-local" step="1" name="signEnd" value="' + SL.esc(toLocalInput(form.signEnd)) + '" /></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">赛事说明</label><div class="el-form-item__content"><textarea class="el-textarea__inner" name="description" rows="3" placeholder="请输入赛事说明">' + SL.esc(form.description) + '</textarea></div></div>' +
        '</form>',
      footerHtml:
        '<button type="button" class="el-button" data-dialog-close>取消</button>' +
        '<button type="button" class="el-button el-button--primary" id="btn-save-event">保存</button>'
    });
    const formEl = dlg.body.querySelector('#event-form');
    const validator = SL.bindForm(formEl, {
      name: [{ required: true, message: '请输入赛事名称' }],
      type: [{ required: true, message: '请选择赛事类型' }],
      location: [{ required: true, message: '请输入比赛地点' }],
      eventDate: [
        { required: true, message: '请选择比赛日期' },
        {
          validator: function (value) {
            if (value && value < today) return '比赛日期不能早于今天';
            return '';
          }
        }
      ],
      signStart: [
        { required: true, message: '请选择报名开始时间' },
        {
          validator: function (value) {
            if (value && value.slice(0, 10) < today) return '报名开始日期不能早于今天';
            const end = SL.fieldValue(formEl, 'signEnd');
            if (value && end && new Date(end) <= new Date(value)) return '报名开始时间必须早于报名截止时间';
            return '';
          }
        }
      ],
      signEnd: [
        { required: true, message: '请选择报名截止时间' },
        {
          validator: function (value) {
            if (value && value.slice(0, 10) < today) return '报名截止日期不能早于今天';
            const start = SL.fieldValue(formEl, 'signStart');
            const eventDate = SL.fieldValue(formEl, 'eventDate');
            if (value && start && new Date(value) <= new Date(start)) return '报名截止时间必须晚于报名开始时间';
            if (value && eventDate && value.slice(0, 10) > eventDate) return '报名截止时间不能晚于比赛日期';
            return '';
          }
        }
      ]
    });
    dlg.footer.querySelector('#btn-save-event').addEventListener('click', async function () {
      if (!validator.validate()) return;
      const payload = {
        id: form.id,
        name: String(SL.fieldValue(formEl, 'name')).trim(),
        type: Number(SL.fieldValue(formEl, 'type') || 1),
        location: SL.fieldValue(formEl, 'location'),
        eventDate: SL.fieldValue(formEl, 'eventDate'),
        signStart: SL.fieldValue(formEl, 'signStart'),
        signEnd: SL.fieldValue(formEl, 'signEnd'),
        description: SL.fieldValue(formEl, 'description'),
        cover: form.cover || ''
      };
      try {
        await SL.api.post('/admin/events/save', payload);
        SL.toast(form.id ? '赛事已更新' : '赛事已创建', 'success');
        dlg.close();
        await listCtrl.load();
      } catch (e) {
        /* 统一提示 */
      }
    });
  }

  async function changeStatus(row, status) {
    const map = { 1: '赛事已发布', 2: '赛事已结束', 3: '赛事已下架' };
    await SL.api.post('/admin/events/status', { id: row.id, status: status });
    SL.toast(map[status] || '状态已更新', 'success');
    await listCtrl.load();
  }

  listCtrl = SL.createList({
    initialQuery: { keyword: '', type: '', status: '' },
    fetcher: function (params) {
      return SL.api.get('/events', SL.compactParams(params));
    },
    tableEl: tableEl,
    pagerEl: pagerEl,
    emptyText: '暂无赛事',
    columns: [
      { label: '赛事名称', key: 'name' },
      { label: '类型', width: '90px', render: function (r) { return SL.statusTag('eventType', r.type); } },
      { label: '地点', key: 'location' },
      { label: '比赛日期', key: 'eventDate', width: '110px' },
      { label: '报名截止', width: '150px', render: function (r) { return SL.esc(SL.formatDateTime(r.signEnd)); } },
      { label: '状态', width: '100px', render: function (r) { return SL.statusTag('eventStatus', r.status); } },
      {
        label: '操作', width: '320px', fixed: 'right',
        render: function (r) {
          let html =
            '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit="' + SL.esc(r.id) + '">编辑</button>' +
            '<button type="button" class="el-button el-button--small" data-groups="' + SL.esc(r.id) + '">组别</button>';
          if (Number(r.status) === 1) {
            html +=
              '<button type="button" class="el-button el-button--warning el-button--small is-plain" data-finish="' + SL.esc(r.id) + '">结束</button>' +
              '<button type="button" class="el-button el-button--danger el-button--small is-plain" data-offline="' + SL.esc(r.id) + '">下架</button>';
          } else {
            html += '<button type="button" class="el-button el-button--success el-button--small is-plain" data-publish="' + SL.esc(r.id) + '">发布</button>';
          }
          return html;
        }
      }
    ]
  });

  function findRow(id) {
    return listCtrl.state.rows.find(function (r) { return String(r.id) === String(id); });
  }

  tableEl.addEventListener('click', function (event) {
    const editBtn = event.target.closest('[data-edit]');
    if (editBtn) {
      const row = findRow(editBtn.getAttribute('data-edit'));
      if (row) openEditor(row);
      return;
    }
    const groupBtn = event.target.closest('[data-groups]');
    if (groupBtn) {
      location.href = SL.ctx() + '/admin/events/' + groupBtn.getAttribute('data-groups') + '/groups';
      return;
    }
    const finishBtn = event.target.closest('[data-finish]');
    if (finishBtn) {
      const row = findRow(finishBtn.getAttribute('data-finish'));
      if (row) SL.confirmAction('确定结束该赛事吗？结束后不再接受报名。', function () { return changeStatus(row, 2); });
      return;
    }
    const offlineBtn = event.target.closest('[data-offline]');
    if (offlineBtn) {
      const row = findRow(offlineBtn.getAttribute('data-offline'));
      if (row) SL.confirmAction('确定下架该赛事吗？', function () { return changeStatus(row, 3); });
      return;
    }
    const publishBtn = event.target.closest('[data-publish]');
    if (publishBtn) {
      const row = findRow(publishBtn.getAttribute('data-publish'));
      if (row) changeStatus(row, 1).catch(function () {});
    }
  });

  document.getElementById('btn-create').addEventListener('click', function () { openEditor(null); });
  document.getElementById('btn-search').addEventListener('click', function () {
    listCtrl.state.query.keyword = document.getElementById('q-keyword').value.trim();
    listCtrl.state.query.type = document.getElementById('q-type').value;
    listCtrl.state.query.status = document.getElementById('q-status').value;
    listCtrl.search();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    document.getElementById('q-keyword').value = '';
    document.getElementById('q-type').value = '';
    document.getElementById('q-status').value = '';
    Object.assign(listCtrl.state.query, { keyword: '', type: '', status: '' });
    listCtrl.reset();
  });
  document.getElementById('q-keyword').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') document.getElementById('btn-search').click();
  });
})();
