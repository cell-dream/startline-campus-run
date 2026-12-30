(function () {
  const SL = window.SL;
  const grid = document.getElementById('event-grid');
  const empty = document.getElementById('event-empty');
  const pager = document.getElementById('event-pager');
  const totalEl = document.getElementById('event-total');
  const state = { page: 1, size: 20, total: 0, keyword: '', type: '', status: '', loading: false };

  function fillSelect(id, options, placeholder) {
    const el = document.getElementById(id);
    options.forEach(function (item) {
      const opt = document.createElement('option');
      opt.value = item.value;
      opt.textContent = item.label;
      el.appendChild(opt);
    });
    el.setAttribute('data-placeholder', placeholder);
  }
  fillSelect('q-type', SL.statusOptions('eventType'), '赛事类型');
  fillSelect('q-status', SL.statusOptions('eventStatus'), '赛事状态');

  function cardHtml(event) {
    const typeText = SL.statusLabel('eventType', event.type);
    const signRange = SL.formatDateTime(event.signStart) + ' ~ ' + SL.formatDateTime(event.signEnd);
    return (
      '<article class="event-card">' +
      '<header class="event-card__head"><h3 class="event-card__title">' + SL.esc(event.name) + '</h3>' + SL.statusTag('eventStatus', event.status) + '</header>' +
      '<p class="event-card__desc">' + SL.esc(event.description || '暂无赛事说明') + '</p>' +
      '<dl class="event-card__meta">' +
      '<div><dt>类型</dt><dd>' + SL.esc(typeText) + '</dd></div>' +
      '<div><dt>地点</dt><dd>' + SL.esc(event.location || '—') + '</dd></div>' +
      '<div><dt>比赛日期</dt><dd>' + SL.esc(event.eventDate || '—') + '</dd></div>' +
      '<div><dt>报名组别</dt><dd>' + SL.esc(event.groupCount != null ? event.groupCount + ' 个组别' : '—') + '</dd></div>' +
      '<div><dt>报名时间</dt><dd>' + SL.esc(signRange) + '</dd></div>' +
      '</dl>' +
      '<footer class="event-card__foot"><button type="button" class="el-button el-button--primary el-button--small" data-view="' + SL.esc(event.id) + '">查看详情</button></footer>' +
      '</article>'
    );
  }

  function renderPager() {
    SL.renderPagination(pager, {
      page: state.page,
      size: state.size,
      total: state.total,
      onChange: function (next) {
        state.page = next.page;
        state.size = next.size;
        load();
      }
    });
  }

  async function load() {
    state.loading = true;
    SL.setLoading(grid, true);
    try {
      const data = await SL.api.get('/events', SL.compactParams({
        keyword: state.keyword, type: state.type, status: state.status, page: state.page, size: state.size
      }));
      const rows = SL.toList(data);
      state.total = Number((data && data.total) || rows.length) || 0;
      grid.innerHTML = rows.map(cardHtml).join('');
      totalEl.textContent = state.total;
      empty.hidden = rows.length > 0;
    } catch (e) {
      grid.innerHTML = '';
      state.total = 0;
      totalEl.textContent = '0';
      empty.hidden = false;
    } finally {
      state.loading = false;
      SL.setLoading(grid, false);
      renderPager();
    }
  }

  grid.addEventListener('click', function (event) {
    const btn = event.target.closest('[data-view]');
    if (!btn) return;
    location.href = SL.ctx() + '/events/' + btn.getAttribute('data-view');
  });

  document.getElementById('btn-search').addEventListener('click', function () {
    state.keyword = document.getElementById('q-keyword').value.trim();
    state.type = document.getElementById('q-type').value;
    state.status = document.getElementById('q-status').value;
    state.page = 1;
    load();
  });
  document.getElementById('btn-reset').addEventListener('click', function () {
    document.getElementById('q-keyword').value = '';
    document.getElementById('q-type').value = '';
    document.getElementById('q-status').value = '';
    state.keyword = '';
    state.type = '';
    state.status = '';
    state.page = 1;
    load();
  });
  document.getElementById('q-keyword').addEventListener('keyup', function (event) {
    if (event.key === 'Enter') document.getElementById('btn-search').click();
  });
  load();
})();
