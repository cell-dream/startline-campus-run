(function () {
  const SL = window.SL;
  const typeEl = document.getElementById('stats-type');
  const eventEl = document.getElementById('stats-event');
  const chartEl = document.getElementById('stats-chart');
  const emptyEl = document.getElementById('stats-empty');
  const wrap = document.getElementById('stats-wrap');
  const TYPE_LABELS = {
    registration: '报名统计',
    checkin: '签到统计',
    run: '长跑完成统计',
    fitness: '体测合格统计',
    survey: '问卷分布'
  };
  let chart = null;
  let chartData = { categories: [], values: [] };

  function normalize(data) {
    if (!data) return { categories: [], values: [] };
    if (Array.isArray(data.categories) && Array.isArray(data.values)) {
      return {
        categories: data.categories.map(function (item) { return String(item); }),
        values: data.values.map(function (item) { return Number(item) || 0; })
      };
    }
    let rows = [];
    if (Array.isArray(data)) rows = data;
    else if (Array.isArray(data.list)) rows = data.list;
    else if (Array.isArray(data.items)) rows = data.items;
    return {
      categories: rows.map(function (item) { return String(item.name || item.label || item.key || ''); }),
      values: rows.map(function (item) { return Number(item.value || item.count || item.total || 0) || 0; })
    };
  }

  function renderChart() {
    const hasData = chartData.categories.length > 0;
    chartEl.hidden = !hasData;
    emptyEl.hidden = hasData;
    if (!hasData) return;
    if (!chart) chart = echarts.init(chartEl);
    const label = TYPE_LABELS[typeEl.value] || '统计';
    chart.setOption(
      {
        tooltip: { trigger: 'axis' },
        grid: { left: 48, right: 24, top: 32, bottom: 44 },
        xAxis: { type: 'category', data: chartData.categories, axisLabel: { color: '#64748b' } },
        yAxis: { type: 'value', axisLabel: { color: '#64748b' }, splitLine: { lineStyle: { color: '#e2e8f0' } } },
        series: [
          {
            name: label,
            type: 'bar',
            data: chartData.values,
            barMaxWidth: 36,
            itemStyle: { color: '#14532d', borderRadius: [4, 4, 0, 0] }
          }
        ]
      },
      true
    );
    chart.resize();
  }

  async function load() {
    SL.setLoading(wrap, true);
    try {
      const params = { type: typeEl.value };
      if (eventEl.value) params.eventId = eventEl.value;
      const data = await SL.api.get('/admin/stats', params);
      chartData = normalize(data);
    } catch (e) {
      chartData = { categories: [], values: [] };
    } finally {
      SL.setLoading(wrap, false);
    }
    renderChart();
  }

  async function loadEvents() {
    try {
      const data = await SL.api.get('/events', { page: 1, size: 100 });
      const rows = SL.toList(data);
      eventEl.innerHTML =
        '<option value="">全部赛事</option>' +
        rows
          .map(function (item) {
            return '<option value="' + SL.esc(item.id) + '">' + SL.esc(item.name) + '</option>';
          })
          .join('');
    } catch (e) {
      eventEl.innerHTML = '<option value="">全部赛事</option>';
    }
  }

  typeEl.addEventListener('change', load);
  eventEl.addEventListener('change', load);
  document.getElementById('btn-stats-refresh').addEventListener('click', load);
  window.addEventListener('resize', function () {
    if (chart) chart.resize();
  });
  window.addEventListener('beforeunload', function () {
    if (chart) {
      chart.dispose();
      chart = null;
    }
  });

  (async function init() {
    await loadEvents();
    await load();
  })();
})();
