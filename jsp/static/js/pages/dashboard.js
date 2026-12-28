(function () {
  const SL = window.SL;
  const STATUS_COLORS = { '待审核': '#e6a23c', '已通过': '#16a34a', '已驳回': '#dc2626', '已退赛': '#94a3b8' };
  const grid = document.getElementById('stat-grid');
  const chartEl = document.getElementById('status-chart');
  const centerEl = document.getElementById('status-chart-center');
  const emptyEl = document.getElementById('status-chart-empty');
  const totalEl = document.getElementById('status-total');
  const wrap = document.getElementById('status-chart-wrap');
  const page = document.getElementById('dashboard-page');
  let chart = null;
  let distribution = { categories: [], values: [] };

  function cardList(source) {
    const s = source || {};
    return [
      { label: '进行中赛事', value: SL.pickValue(s, ['activeEventCount', 'activeEvents', 'publishedEventCount', 'eventCount']) },
      { label: '报名总数', value: SL.pickValue(s, ['registrationTotal', 'registrationCount', 'totalRegistrations', 'registeredCount']) },
      { label: '待审核报名', value: SL.pickValue(s, ['pendingRegistrationCount', 'pendingRegistrations', 'pendingReviewCount']), warn: true },
      { label: '待审核跑步记录', value: SL.pickValue(s, ['pendingRunRecordCount', 'pendingRunRecords', 'pendingRecordCount']), warn: true },
      { label: '待审核补测资格', value: SL.pickValue(s, ['pendingEligibilityCount', 'pendingEligibility', 'eligibilityPendingCount']), warn: true },
      { label: '当前在线', value: SL.pickValue(s, ['onlineUsers', 'onlineCount']) }
    ];
  }

  function renderCards(source) {
    grid.innerHTML = cardList(source)
      .map(function (card) {
        const value = card.value === undefined || card.value === null ? '—' : card.value;
        return (
          '<div class="stat-card"><div class="stat-card__label">' + SL.esc(card.label) + '</div>' +
          '<div class="stat-card__value' + (card.warn ? ' stat-card__value--warn' : '') + '">' + SL.esc(value) + '</div></div>'
        );
      })
      .join('');
  }

  function normalizeStatus(data) {
    if (!data) return { categories: [], values: [] };
    if (Array.isArray(data.categories) && Array.isArray(data.values)) {
      return {
        categories: data.categories.map(function (item) { return String(item); }),
        values: data.values.map(function (item) { return Number(item) || 0; })
      };
    }
    const rows = Array.isArray(data) ? data : Array.isArray(data.list) ? data.list : [];
    return {
      categories: rows.map(function (item) { return String(item.name || item.label || item.key || ''); }),
      values: rows.map(function (item) { return Number(item.value || item.count || item.total || 0) || 0; })
    };
  }

  function renderChart() {
    const hasData = distribution.categories.length > 0;
    chartEl.hidden = !hasData;
    centerEl.hidden = !hasData;
    emptyEl.hidden = hasData;
    if (!hasData) {
      if (chart) {
        chart.dispose();
        chart = null;
      }
      return;
    }
    totalEl.textContent = distribution.values.reduce(function (sum, v) { return sum + (Number(v) || 0); }, 0);
    if (!chart) chart = echarts.init(chartEl);
    chart.setOption(
      {
        tooltip: { trigger: 'item', formatter: '{b}：{c}（{d}%）' },
        legend: {
          orient: 'vertical',
          right: 16,
          top: 'middle',
          itemWidth: 10,
          itemHeight: 10,
          textStyle: { color: '#475569', fontSize: 12 }
        },
        series: [
          {
            name: '报名状态分布',
            type: 'pie',
            radius: ['55%', '75%'],
            center: ['36%', '50%'],
            avoidLabelOverlap: false,
            label: { show: false },
            labelLine: { show: false },
            data: distribution.categories.map(function (name, index) {
              return { name: name, value: distribution.values[index], itemStyle: { color: STATUS_COLORS[name] || '#94a3b8' } };
            })
          }
        ]
      },
      true
    );
    chart.resize();
  }

  async function load() {
    SL.setLoading(page, true);
    try {
      const results = await Promise.all([
        SL.api.get('/admin/stats/overview').catch(function () { return null; }),
        SL.api.get('/admin/stats', { type: 'registrationStatus' }).catch(function () { return null; })
      ]);
      renderCards(results[0] || {});
      distribution = normalizeStatus(results[1]);
    } finally {
      SL.setLoading(page, false);
    }
    renderChart();
  }

  grid.addEventListener('click', function () {});
  document.querySelectorAll('[data-path]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      location.href = SL.ctx() + btn.getAttribute('data-path');
    });
  });
  document.getElementById('btn-refresh').addEventListener('click', load);
  window.addEventListener('resize', function () {
    if (chart) chart.resize();
  });
  window.addEventListener('beforeunload', function () {
    if (chart) {
      chart.dispose();
      chart = null;
    }
  });
  load();
})();
