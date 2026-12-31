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

  function genderOptions(selected) {
    return SL.statusOptions('genderLimit')
      .map(function (item) {
        return '<option value="' + item.value + '"' + (Number(selected) === item.value ? ' selected' : '') + '>' + SL.esc(item.label) + '</option>';
      })
      .join('');
  }

  function groupRowHtml(group) {
    const g = Object.assign(
      { id: null, name: '', distanceKm: 0, quota: 100, fee: 0, genderLimit: 0, status: 1, signedCount: 0 },
      group || {}
    );
    return (
      '<div class="event-group-row" data-id="' + (g.id ? SL.esc(g.id) : '') + '" data-status="' + Number(g.status || 1) + '" data-signed="' + Number(g.signedCount || 0) + '" ' +
      'style="display:grid;grid-template-columns:minmax(120px,1.5fr) 72px 72px 76px 108px auto;gap:6px;align-items:center;margin-bottom:8px">' +
      '<input class="el-input__inner" data-gfield="name" placeholder="如：男子10公里" value="' + SL.esc(g.name || '') + '" />' +
      '<input class="el-input__inner" data-gfield="distanceKm" type="number" min="0" step="0.5" value="' + SL.esc(g.distanceKm == null ? 0 : g.distanceKm) + '" />' +
      '<input class="el-input__inner" data-gfield="quota" type="number" min="1" step="10" value="' + SL.esc(g.quota == null ? 100 : g.quota) + '" />' +
      '<input class="el-input__inner" data-gfield="fee" type="number" min="0" step="1" value="' + SL.esc(g.fee == null ? 0 : g.fee) + '" />' +
      '<select class="el-select" data-gfield="genderLimit">' + genderOptions(g.genderLimit) + '</select>' +
      (g.id
        ? '<span class="muted" style="font-size:12px;white-space:nowrap">已有组别</span>'
        : '<button type="button" class="el-button el-button--danger el-button--small is-plain" data-remove-group>删除</button>') +
      '</div>'
    );
  }

  async function openEditor(row) {
    const form = Object.assign(
      { id: null, name: '', type: 1, location: '', eventDate: '', signStart: '', signEnd: '', description: '', cover: '' },
      row || {}
    );
    const today = todayText();
    const isNew = !form.id;
    let existingGroups = [];
    if (form.id) {
      try {
        existingGroups = SL.toList(await SL.api.get('/admin/groups', { eventId: form.id }));
      } catch (e) {
        existingGroups = [];
      }
    }
    if (!existingGroups.length) {
      existingGroups = [{ name: '', distanceKm: 0, quota: 100, fee: 0, genderLimit: 0, status: 1 }];
    }
    const canPublish = isNew || Number(form.status) === 0;
    const dlg = SL.openDialog({
      title: form.id ? '编辑赛事' : '新建赛事',
      width: '760px',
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
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">赛事说明</label><div class="el-form-item__content"><textarea class="el-textarea__inner" name="description" rows="2" placeholder="请输入赛事说明">' + SL.esc(form.description) + '</textarea></div></div>' +
        '<div class="el-form-item"><label class="el-form-item__label" style="width:100px">报名组别</label><div class="el-form-item__content">' +
        '<div class="muted" style="font-size:12px;margin-bottom:8px">每个赛事至少保留一个启用的报名组别；发布前会检查组别，避免忘记配置。</div>' +
        '<div style="display:grid;grid-template-columns:minmax(120px,1.5fr) 72px 72px 76px 108px auto;gap:6px;font-size:12px;color:#909399;margin-bottom:4px"><span>组别名称*</span><span>距离(km)</span><span>名额*</span><span>费用(元)</span><span>性别限制</span><span>操作</span></div>' +
        '<div id="event-group-rows">' + existingGroups.map(groupRowHtml).join('') + '</div>' +
        '<button type="button" class="el-button el-button--primary el-button--small is-plain" id="btn-add-group">+ 添加组别</button>' +
        '</div></div>' +
        '</form>',
      footerHtml:
        '<button type="button" class="el-button" data-dialog-close>取消</button>' +
        '<button type="button" class="el-button el-button--primary" id="btn-save-event">' + (isNew ? '保存草稿' : '保存') + '</button>' +
        (canPublish ? '<button type="button" class="el-button el-button--success" id="btn-publish-event" disabled>保存并发布</button>' : '')
    });
    const formEl = dlg.body.querySelector('#event-form');
    const groupRowsEl = dlg.body.querySelector('#event-group-rows');
    let saving = false;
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

    dlg.body.querySelector('#btn-add-group').addEventListener('click', function () {
      groupRowsEl.insertAdjacentHTML('beforeend', groupRowHtml(null));
      updatePublishButton();
    });
    groupRowsEl.addEventListener('click', function (event) {
      const removeBtn = event.target.closest('[data-remove-group]');
      if (!removeBtn) return;
      const rowEl = removeBtn.closest('.event-group-row');
      if (rowEl) rowEl.remove();
      updatePublishButton();
    });
    groupRowsEl.addEventListener('input', updatePublishButton);
    groupRowsEl.addEventListener('change', updatePublishButton);
    formEl.addEventListener('input', updatePublishButton);
    formEl.addEventListener('change', updatePublishButton);

    function collectGroups() {
      const rowEls = Array.from(groupRowsEl.querySelectorAll('.event-group-row'));
      if (!rowEls.length) {
        throw new Error('请至少填写一个报名组别');
      }
      return rowEls.map(function (rowEl, index) {
        const label = '第 ' + (index + 1) + ' 个组别';
        const name = String(rowEl.querySelector('[data-gfield="name"]').value || '').trim();
        if (!name) throw new Error(label + '名称不能为空');
        const distanceKm = rowEl.querySelector('[data-gfield="distanceKm"]').value === ''
          ? 0 : Number(rowEl.querySelector('[data-gfield="distanceKm"]').value);
        if (!isFinite(distanceKm) || distanceKm < 0 || distanceKm > 999.99) {
          throw new Error(label + '距离应在 0 ~ 999.99 公里之间');
        }
        const quota = Number(rowEl.querySelector('[data-gfield="quota"]').value);
        if (!Number.isInteger(quota) || quota < 1 || quota > 100000) {
          throw new Error(label + '名额应为 1 ~ 100000 的整数');
        }
        const signed = Number(rowEl.dataset.signed || 0);
        if (quota < signed) {
          throw new Error(label + '名额不能小于已报名人数 ' + signed);
        }
        const fee = rowEl.querySelector('[data-gfield="fee"]').value === ''
          ? 0 : Number(rowEl.querySelector('[data-gfield="fee"]').value);
        if (!isFinite(fee) || fee < 0) {
          throw new Error(label + '费用不能为负数');
        }
        const genderLimit = Number(rowEl.querySelector('[data-gfield="genderLimit"]').value || 0);
        return {
          id: rowEl.dataset.id ? Number(rowEl.dataset.id) : null,
          name: name,
          distanceKm: distanceKm,
          quota: quota,
          fee: fee,
          genderLimit: genderLimit,
          status: Number(rowEl.dataset.status || 1)
        };
      });
    }

    function publishReady() {
      const name = String(SL.fieldValue(formEl, 'name') || '').trim();
      const location = String(SL.fieldValue(formEl, 'location') || '').trim();
      const eventDate = String(SL.fieldValue(formEl, 'eventDate') || '');
      const signStart = String(SL.fieldValue(formEl, 'signStart') || '');
      const signEnd = String(SL.fieldValue(formEl, 'signEnd') || '');
      if (!name || !location || !eventDate || !signStart || !signEnd) return false;
      if (eventDate < today || signStart.slice(0, 10) < today || signEnd.slice(0, 10) < today) return false;
      if (!(new Date(signEnd) > new Date(signStart))) return false;
      if (signEnd.slice(0, 10) > eventDate) return false;
      try {
        collectGroups();
      } catch (e) {
        return false;
      }
      return true;
    }

    function updatePublishButton() {
      const publishBtn = dlg.footer.querySelector('#btn-publish-event');
      if (!publishBtn) return;
      publishBtn.disabled = saving || !publishReady();
    }
    updatePublishButton();

    async function submitEvent(publish) {
      if (saving) return;
      if (!validator.validate()) return;
      let groupsPayload;
      try {
        groupsPayload = collectGroups();
      } catch (err) {
        SL.toast(err.message || '请检查报名组别信息', 'error');
        return;
      }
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
      saving = true;
      const saveBtn = dlg.footer.querySelector('#btn-save-event');
      const publishBtn = dlg.footer.querySelector('#btn-publish-event');
      [saveBtn, publishBtn].forEach(function (btn) { if (btn) btn.disabled = true; });
      // 发布按钮在保存/发布过程中保持禁用，完成后按规则重新计算状态
      try {
        const saved = await SL.api.post('/admin/events/save', payload);
        const eventId = (saved && saved.id) || form.id;
        if (!eventId) throw new Error('保存赛事失败，请重试');
        form.id = eventId;
        for (let i = 0; i < groupsPayload.length; i++) {
          const group = groupsPayload[i];
          const groupBody = {
            eventId: eventId,
            name: group.name,
            distanceKm: group.distanceKm,
            quota: group.quota,
            fee: group.fee,
            genderLimit: group.genderLimit,
            status: group.status
          };
          if (group.id) groupBody.id = group.id;
          const savedGroup = await SL.api.post('/admin/groups/save', groupBody);
          const rowEl = groupRowsEl.querySelectorAll('.event-group-row')[i];
          if (rowEl && savedGroup && savedGroup.id) {
            rowEl.dataset.id = savedGroup.id;
          }
        }
        if (publish) {
          await SL.api.post('/admin/events/status', { id: eventId, status: 1 });
        }
        SL.toast(publish ? '赛事已保存并发布' : (isNew ? '赛事已保存为草稿' : '赛事已更新'), 'success');
        dlg.close();
        await listCtrl.load();
      } catch (e) {
        /* 统一错误提示；如赛事已保存，再次点击会继续更新而不是重复创建 */
      } finally {
        saving = false;
        if (saveBtn) saveBtn.disabled = false;
        updatePublishButton();
      }
    }

    dlg.footer.querySelector('#btn-save-event').addEventListener('click', function () { submitEvent(false); });
    const publishBtn = dlg.footer.querySelector('#btn-publish-event');
    if (publishBtn) publishBtn.addEventListener('click', function () { submitEvent(true); });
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
        label: '操作', width: '300px', fixed: 'right',
        render: function (r) {
          const status = Number(r.status);
          let html =
            '<button type="button" class="el-button el-button--primary el-button--small is-plain" data-edit="' + SL.esc(r.id) + '">编辑</button>' +
            '<button type="button" class="el-button el-button--small" data-groups="' + SL.esc(r.id) + '">组别</button>';
          if (status === 1) {
            html +=
              '<button type="button" class="el-button el-button--warning el-button--small is-plain" data-finish="' + SL.esc(r.id) + '">结束</button>' +
              '<button type="button" class="el-button el-button--danger el-button--small is-plain" data-offline="' + SL.esc(r.id) + '">下架</button>';
          } else if (status === 0) {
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
      if (row) openEditor(row);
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
