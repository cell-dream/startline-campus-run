(function () {
  const SL = window.SL;
  const STATUS_COLORS = { 0: '#e6a23c', 1: '#16a34a', 2: '#dc2626', 3: '#94a3b8', 4: '#f59e0b' };
  const UNKNOWN_STATUS_COLOR = '#64748b';

  const grid = document.getElementById('stat-grid');
  const page = document.getElementById('dashboard-page');
  const refreshBtn = document.getElementById('btn-refresh');
  const summaryEl = document.getElementById('sd-summary');
  const wrapEl = document.getElementById('sd-wrap');
  const chartEl = document.getElementById('sd-chart');
  const centerEl = document.getElementById('sd-center');
  const centerLabelEl = document.getElementById('sd-center-label');
  const centerValueEl = document.getElementById('sd-center-value');
  const centerSubEl = document.getElementById('sd-center-sub');
  const emptyEl = document.getElementById('sd-empty');
  const breakdownEl = document.getElementById('sd-breakdown');
  const warningEl = document.getElementById('sd-warning');
  const eventSelect = document.getElementById('sd-event');
  const modeGroup = document.getElementById('sd-mode-group');
  const typeGroup = document.getElementById('sd-type-group');
  const exportBtn = document.getElementById('sd-export');
  const panelCharts = { participation: null, run: null, fitness: null };

  const state = {
    overview: {},
    distribution: buildStatusDistribution(null),
    events: [],
    selectedEventId: '',
    mode: 'percent',
    chartType: 'donut',
    activeName: '',
    compact: false,
    loading: false,
    chart: null
  };

  /* ============ 状态分布数据处理（与看板状态分布组件保持一致） ============ */

  function formatCount(value) {
    const num = Number(value);
    return Number.isFinite(num) ? Math.round(num).toLocaleString('zh-CN') : '0';
  }

  function canonicalOptions() {
    return SL.statusOptions('registrationStatus');
  }

  function toPairs(data) {
    if (!data) return [];
    if (Array.isArray(data.categories) && Array.isArray(data.values)) {
      const length = Math.max(data.categories.length, data.values.length);
      const pairs = [];
      for (let i = 0; i < length; i += 1) {
        pairs.push({ key: data.categories[i], value: data.values[i] });
      }
      return pairs;
    }
    const rows = Array.isArray(data)
      ? data
      : [data.list, data.items, data.rows].find(function (item) { return Array.isArray(item); }) || [];
    return rows.map(function (row) {
      return {
        key: row && (row.name !== undefined ? row.name : row.label !== undefined ? row.label : row.key !== undefined ? row.key : row.status),
        value: row && (row.value !== undefined ? row.value : row.count !== undefined ? row.count : row.total !== undefined ? row.total : 0)
      };
    });
  }

  function resolveCode(key, canonical) {
    const raw = String(key === null || key === undefined ? '' : key).trim();
    if (!raw) return null;
    const matched = canonical.find(function (option) {
      return String(option.value) === raw || option.label === raw;
    });
    return matched ? matched.value : raw;
  }

  function toCount(value) {
    const num = Number(value);
    return Number.isFinite(num) && num > 0 ? Math.round(num) : 0;
  }

  function calculatePercents(values) {
    const total = values.reduce(function (sum, value) { return sum + value; }, 0);
    if (total <= 0) {
      return values.map(function () { return 0; });
    }
    const scaled = values.map(function (value) { return (value / total) * 1000; });
    const tenths = scaled.map(function (value, index) {
      return values[index] > 0 ? Math.floor(value) : 0;
    });
    let remainder = 1000 - tenths.reduce(function (sum, value) { return sum + value; }, 0);
    const candidates = scaled
      .map(function (value, index) {
        return { index: index, fraction: values[index] > 0 ? value - Math.floor(value) : -1 };
      })
      .filter(function (entry) { return entry.fraction > 0; })
      .sort(function (a, b) { return b.fraction - a.fraction || a.index - b.index; });
    for (let i = 0; remainder > 0 && i < candidates.length; i += 1) {
      tenths[candidates[i % candidates.length].index] += 1;
      remainder -= 1;
    }
    return tenths.map(function (value) { return value / 10; });
  }

  function buildStatusDistribution(data) {
    const canonical = canonicalOptions();
    const buckets = {};
    canonical.forEach(function (option) { buckets[option.value] = 0; });
    const extras = {};

    toPairs(data).forEach(function (pair) {
      const code = resolveCode(pair.key, canonical);
      if (code === null) return;
      const value = toCount(pair.value);
      if (Object.prototype.hasOwnProperty.call(buckets, code)) {
        buckets[code] += value;
      } else {
        extras[code] = (extras[code] || 0) + value;
      }
    });

    const rawItems = canonical.map(function (option) {
      return {
        code: option.value,
        name: option.label,
        value: buckets[option.value],
        color: STATUS_COLORS[option.value] || UNKNOWN_STATUS_COLOR
      };
    });
    Object.keys(extras).forEach(function (name) {
      rawItems.push({ code: null, name: String(name), value: extras[name], color: UNKNOWN_STATUS_COLOR });
    });
    const percents = calculatePercents(rawItems.map(function (item) { return item.value; }));
    const items = rawItems.map(function (item, index) {
      return Object.assign({}, item, { percent: percents[index] });
    });
    const total = items.reduce(function (sum, item) { return sum + item.value; }, 0);
    return {
      items: items,
      total: total,
      hasData: total > 0,
      seriesData: items.map(function (item) {
        return {
          name: item.name,
          value: item.value,
          code: item.code,
          percent: item.percent,
          itemStyle: { color: item.color }
        };
      })
    };
  }

  function findStatusItem(distribution, name) {
    return (distribution && distribution.items || []).find(function (item) { return item.name === name; }) || null;
  }

  function itemByCode(distribution, code) {
    return (distribution && distribution.items || []).find(function (item) { return item.code === code; }) || null;
  }

  function buildDistributionSummary(distribution) {
    const total = (distribution && distribution.total) || 0;
    const pending = itemByCode(distribution, 0) || { value: 0, percent: 0 };
    const approved = itemByCode(distribution, 1) || { value: 0, percent: 0 };
    const rejected = itemByCode(distribution, 2) || { value: 0, percent: 0 };
    const withdrawn = itemByCode(distribution, 3) || { value: 0, percent: 0 };
    return {
      total: total,
      approvedRate: total > 0 ? Number(((approved.value / total) * 100).toFixed(1)) : 0,
      pendingCount: pending.value,
      pendingPercent: pending.percent,
      approvedCount: approved.value,
      rejectedCount: rejected.value,
      withdrawnCount: withdrawn.value,
      abnormalCount: rejected.value + withdrawn.value
    };
  }

  function scopeLabel() {
    const selected = state.events.find(function (event) {
      return String(event.id) === String(state.selectedEventId);
    });
    return selected ? selected.name : '全部赛事';
  }

  function escapeCsvCell(value) {
    const text = String(value === null || value === undefined ? '' : value);
    return /[",\r\n]/.test(text) ? '"' + text.replace(/"/g, '""') + '"' : text;
  }

  function toDistributionCsv(distribution) {
    const scope = scopeLabel();
    const rows = [['统计范围', '报名状态', '数量', '占比']];
    (distribution && distribution.items || []).forEach(function (item) {
      rows.push([scope, item.name, item.value, item.percent.toFixed(1) + '%']);
    });
    rows.push([scope, '合计', (distribution && distribution.total) || 0, '100.0%']);
    return '\uFEFF' + rows.map(function (row) {
      return row.map(escapeCsvCell).join(',');
    }).join('\r\n') + '\r\n';
  }

  function saveTextFile(content, filename, mime) {
    const blob = new Blob([content], { type: mime || 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    document.body.appendChild(link);
    link.click();
    link.remove();
    setTimeout(function () { URL.revokeObjectURL(url); }, 1000);
  }

  /* ============ 顶部指标卡 / 赛事选择 ============ */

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
    grid.innerHTML = cardList(source).map(function (card) {
      const value = card.value === undefined || card.value === null ? '—' : card.value;
      return (
        '<div class="stat-card"><div class="stat-card__label">' + SL.esc(card.label) + '</div>' +
        '<div class="stat-card__value' + (card.warn ? ' stat-card__value--warn' : '') + '">' + SL.esc(value) + '</div></div>'
      );
    }).join('');
  }

  function renderEventOptions() {
    const current = state.selectedEventId;
    eventSelect.innerHTML = '<option value="">全部赛事</option>';
    state.events.forEach(function (event) {
      const option = document.createElement('option');
      option.value = String(event.id);
      option.textContent = event.name || ('赛事 ' + event.id);
      eventSelect.appendChild(option);
    });
    eventSelect.value = current || '';
  }

  function expectedTotal() {
    const value = SL.pickValue(state.overview || {}, [
      'registrationTotal', 'registrationCount', 'totalRegistrations', 'registeredCount'
    ]);
    return value === undefined || value === null ? null : Number(value);
  }

  /* ============ 汇总卡片 / 明细 / 中心文字 ============ */

  function renderSummary() {
    const summary = buildDistributionSummary(state.distribution);
    const cards = [
      { label: '报名总数', value: formatCount(summary.total), sub: '全部状态合计', tone: 'primary' },
      {
        label: '审核通过率',
        value: summary.approvedRate.toFixed(1) + '%',
        sub: formatCount(summary.approvedCount) + ' 条已通过',
        tone: 'success'
      },
      {
        label: '待审核',
        value: formatCount(summary.pendingCount),
        sub: '占比 ' + summary.pendingPercent.toFixed(1) + '%',
        tone: 'warning'
      },
      {
        label: '驳回 / 退赛',
        value: formatCount(summary.abnormalCount),
        sub: '驳回 ' + formatCount(summary.rejectedCount) + ' · 退赛 ' + formatCount(summary.withdrawnCount),
        tone: 'danger'
      }
    ];
    summaryEl.innerHTML = cards.map(function (card) {
      return (
        '<div class="status-summary-card status-summary-card--' + card.tone + '">' +
        '<span class="status-summary-card__label">' + SL.esc(card.label) + '</span>' +
        '<strong class="status-summary-card__value">' + SL.esc(card.value) + '</strong>' +
        '<span class="status-summary-card__sub">' + SL.esc(card.sub) + '</span>' +
        '</div>'
      );
    }).join('');
  }

  function setActiveName(name) {
    const next = name || '';
    if (state.activeName === next) return;
    state.activeName = next;
    renderCenter();
    if (breakdownEl) {
      breakdownEl.querySelectorAll('.status-breakdown__row').forEach(function (row) {
        row.classList.toggle('is-active', row.getAttribute('data-name') === next);
      });
    }
  }

  function renderCenter() {
    const active = state.activeName ? findStatusItem(state.distribution, state.activeName) : null;
    const count = state.distribution.items.length;
    const total = state.distribution.total;
    centerLabelEl.textContent = active ? active.name : '报名总数';
    if (active) {
      centerValueEl.textContent = state.mode === 'percent'
        ? active.percent.toFixed(1) + '%'
        : formatCount(active.value);
      centerSubEl.textContent = state.mode === 'percent'
        ? formatCount(active.value) + ' 条'
        : active.percent.toFixed(1) + '%';
    } else {
      centerValueEl.textContent = state.mode === 'percent' ? '100.0%' : formatCount(total);
      centerSubEl.textContent = state.mode === 'percent'
        ? formatCount(total) + ' 条 · ' + count + ' 类状态'
        : '全部状态';
    }
  }

  function renderBreakdown() {
    if (!state.distribution.hasData) {
      breakdownEl.hidden = true;
      breakdownEl.innerHTML = '';
      return;
    }
    breakdownEl.hidden = false;
    breakdownEl.innerHTML = state.distribution.items.map(function (item) {
      return (
        '<button type="button" class="status-breakdown__row is-clickable" data-name="' + SL.esc(item.name) + '">' +
        '<span class="status-breakdown__dot" style="background:' + SL.esc(item.color) + '"></span>' +
        '<span class="status-breakdown__name">' + SL.esc(item.name) + '</span>' +
        '<span class="status-breakdown__track"><span class="status-breakdown__fill" style="width:' + item.percent + '%;background:' + SL.esc(item.color) + '"></span></span>' +
        '<span class="status-breakdown__value">' + SL.esc(formatCount(item.value)) + ' 条</span>' +
        '<span class="status-breakdown__percent">' + item.percent.toFixed(1) + '%</span>' +
        '</button>'
      );
    }).join('');
    breakdownEl.querySelectorAll('.status-breakdown__row').forEach(function (row) {
      const name = row.getAttribute('data-name');
      row.addEventListener('mouseenter', function () { setActiveName(name); });
      row.addEventListener('mouseleave', function () { setActiveName(''); });
      row.addEventListener('click', function () {
        selectItem(findStatusItem(state.distribution, name));
      });
    });
    if (state.activeName) {
      const activeRow = breakdownEl.querySelector('.status-breakdown__row[data-name="' + state.activeName.replace(/"/g, '\\"') + '"]');
      if (activeRow) activeRow.classList.add('is-active');
    }
  }

  function renderWarning() {
    const expected = expectedTotal();
    const mismatch = expected !== null && !state.selectedEventId && expected !== state.distribution.total;
    if (!mismatch) {
      warningEl.hidden = true;
      warningEl.textContent = '';
      return;
    }
    warningEl.hidden = false;
    warningEl.textContent = '分布合计 ' + formatCount(state.distribution.total) + ' 与概览报名总数 ' +
      formatCount(expected) + ' 不一致，请检查报名状态字段。';
  }

  /* ============ ECharts 图表 ============ */

  function tooltipFormatter(params) {
    const item = findStatusItem(state.distribution, params.name);
    const percent = item ? item.percent : Number(params.percent) || 0;
    const color = item && item.color ? item.color : params.color;
    const scope = scopeLabel();
    return (
      '<div style="min-width:148px">' +
      '<div style="margin-bottom:6px"><span style="display:inline-block;width:8px;height:8px;border-radius:50%;background:' +
      SL.esc(color) + ';margin-right:6px"></span><strong>' + SL.esc(params.name) + '</strong></div>' +
      '<div style="color:#475569">数量：<strong>' + formatCount(item ? item.value : params.value) + '</strong> 条</div>' +
      '<div style="color:#475569">占比：<strong>' + percent.toFixed(1) + '%</strong></div>' +
      '<div style="color:#94a3b8;margin-top:4px">' + SL.esc(scope) + ' · 总数 ' + formatCount(state.distribution.total) + ' 条</div>' +
      '</div>'
    );
  }

  function tooltipConfig() {
    return {
      trigger: 'item',
      confine: true,
      backgroundColor: '#ffffff',
      borderColor: '#e2e8f0',
      borderWidth: 1,
      padding: [10, 12],
      textStyle: { color: '#0f172a', fontSize: 12 },
      extraCssText: 'box-shadow: 0 8px 24px rgba(15,23,42,.12); border-radius: 8px;',
      formatter: tooltipFormatter
    };
  }

  function buildDonutOption() {
    const isCompact = state.compact;
    return {
      tooltip: tooltipConfig(),
      legend: {
        orient: isCompact ? 'horizontal' : 'vertical',
        right: isCompact ? 'center' : 8,
        bottom: isCompact ? 0 : 'middle',
        top: isCompact ? undefined : 'middle',
        itemWidth: 10,
        itemHeight: 10,
        itemGap: isCompact ? 12 : 14,
        selectedMode: false,
        formatter: function (name) {
          const item = findStatusItem(state.distribution, name);
          if (!item) return name;
          return '{name|' + SL.esc(name) + '} {value|' + formatCount(item.value) + '} {percent|' + item.percent.toFixed(1) + '%}';
        },
        textStyle: {
          rich: {
            name: { color: '#334155', fontWeight: 600, fontSize: 12, width: 52 },
            value: { color: '#0f172a', fontWeight: 600, fontSize: 12, width: 44, align: 'right' },
            percent: { color: '#64748b', fontSize: 11, width: 50, align: 'right' }
          }
        }
      },
      series: [
        {
          name: '报名状态分布',
          type: 'pie',
          radius: isCompact ? ['48%', '68%'] : ['54%', '76%'],
          center: isCompact ? ['50%', '42%'] : ['30%', '50%'],
          avoidLabelOverlap: true,
          label: { show: false },
          labelLine: { show: false },
          itemStyle: { borderColor: '#ffffff', borderWidth: 2, borderRadius: 4 },
          emphasis: {
            scale: true,
            scaleSize: 6,
            focus: 'self',
            label: {
              show: true,
              position: 'outside',
              formatter: '{b}: {c} ({d}%)',
              color: '#0f172a',
              fontSize: 12,
              fontWeight: 600
            },
            labelLine: { show: true, length: 8, length2: 8 }
          },
          blur: { itemStyle: { opacity: 0.35 } },
          data: state.distribution.seriesData
        }
      ]
    };
  }

  function buildBarOption() {
    const items = state.distribution.items;
    return {
      tooltip: tooltipConfig(),
      grid: { left: 68, right: 110, top: 8, bottom: 8 },
      xAxis: { type: 'value', show: false, max: 'dataMax' },
      yAxis: {
        type: 'category',
        inverse: true,
        data: items.map(function (item) { return item.name; }),
        axisLine: { show: false },
        axisTick: { show: false },
        axisLabel: { color: '#334155', fontSize: 12, fontWeight: 600 }
      },
      series: [
        {
          name: '报名状态分布',
          type: 'bar',
          barMaxWidth: 18,
          showBackground: true,
          backgroundStyle: { color: '#f1f5f9', borderRadius: 4 },
          data: items.map(function (item) {
            return {
              name: item.name,
              value: item.value,
              code: item.code,
              percent: item.percent,
              itemStyle: { color: item.color, borderRadius: [0, 4, 4, 0] }
            };
          }),
          label: {
            show: true,
            position: 'right',
            formatter: function (params) {
              const item = items[params.dataIndex];
              return formatCount(item.value) + ' 条 · ' + item.percent.toFixed(1) + '%';
            },
            color: '#334155',
            fontSize: 11,
            fontWeight: 600
          },
          emphasis: { focus: 'self', itemStyle: { opacity: 0.85 } }
        }
      ]
    };
  }

  function bindChartEvents() {
    const chart = state.chart;
    if (!chart) return;
    chart.on('mouseover', function (params) {
      if (params.componentType === 'series' || params.componentType === 'legend') {
        setActiveName(params.name || '');
      }
    });
    chart.on('mouseout', function (params) {
      if (params.componentType === 'series' || params.componentType === 'legend') {
        setActiveName('');
      }
    });
    chart.on('globalout', function () { setActiveName(''); });
    chart.on('click', function (params) {
      if (params.componentType !== 'series') return;
      selectItem(findStatusItem(state.distribution, params.name));
    });
  }

  function selectItem(item) {
    if (!item || item.code === null || item.code === undefined) return;
    const query = '?status=' + encodeURIComponent(item.code) +
      (state.selectedEventId ? '&eventId=' + encodeURIComponent(state.selectedEventId) : '');
    location.href = SL.ctx() + '/admin/registrations' + query;
  }

  function renderChart() {
    const hasData = state.distribution.hasData;
    chartEl.hidden = !hasData;
    centerEl.hidden = !hasData || state.chartType === 'bar';
    emptyEl.hidden = hasData || state.loading;
    if (!hasData) {
      if (state.chart) {
        state.chart.dispose();
        state.chart = null;
      }
      return;
    }
    if (!state.chart) {
      state.chart = echarts.init(chartEl);
      bindChartEvents();
    }
    state.chart.setOption(state.chartType === 'bar' ? buildBarOption() : buildDonutOption(), true);
    state.chart.resize();
  }

  function applyCompactMode() {
    if (!wrapEl) return;
    const nextCompact = wrapEl.clientWidth < 520;
    if (nextCompact !== state.compact) {
      state.compact = nextCompact;
      centerEl.classList.toggle('status-distribution__center--compact', state.compact);
      renderChart();
    } else if (state.chart) {
      state.chart.resize();
    }
  }

  function renderAll() {
    renderSummary();
    renderCenter();
    renderBreakdown();
    renderWarning();
    exportBtn.disabled = !state.distribution.hasData;
    renderChart();
  }

  /* ============ 看板附加统计图表 ============ */

  function disposePanelChart(key) {
    if (panelCharts[key]) {
      panelCharts[key].dispose();
      panelCharts[key] = null;
    }
  }

  function comparisonRows(regData, checkinData) {
    const regCats = (regData && regData.categories) || [];
    const regValues = (regData && regData.values) || [];
    const checkinMap = {};
    ((checkinData && checkinData.categories) || []).forEach(function (name, index) {
      checkinMap[String(name)] = Number(((checkinData && checkinData.values) || [])[index] || 0);
    });
    return regCats
      .map(function (name, index) {
        const key = String(name);
        return {
          name: key,
          reg: Number(regValues[index] || 0),
          checkin: Number(checkinMap[key] || 0)
        };
      })
      .filter(function (row) { return row.reg > 0 || row.checkin > 0; })
      .sort(function (a, b) { return b.reg - a.reg || b.checkin - a.checkin; })
      .slice(0, 8);
  }

  function renderParticipationChart(regData, checkinData) {
    const chartEl = document.getElementById('event-participation-chart');
    const emptyEl = document.getElementById('event-participation-empty');
    if (!chartEl || !emptyEl) return;
    const rows = comparisonRows(regData, checkinData);
    if (!rows.length) {
      chartEl.hidden = true;
      emptyEl.hidden = false;
      disposePanelChart('participation');
      return;
    }
    chartEl.hidden = false;
    emptyEl.hidden = true;
    chartEl.style.height = Math.max(300, rows.length * 42 + 84) + 'px';
    if (!panelCharts.participation) panelCharts.participation = echarts.init(chartEl);
    panelCharts.participation.setOption(
      {
        tooltip: {
          trigger: 'axis',
          axisPointer: { type: 'shadow' },
          backgroundColor: '#ffffff',
          borderColor: '#e2e8f0',
          borderWidth: 1,
          textStyle: { color: '#0f172a', fontSize: 12 }
        },
        legend: { top: 0, itemWidth: 12, itemHeight: 10, textStyle: { color: '#334155' } },
        grid: { left: 140, right: 42, top: 36, bottom: 24 },
        xAxis: {
          type: 'value',
          axisLabel: { color: '#64748b' },
          splitLine: { lineStyle: { color: '#eef2f7' } }
        },
        yAxis: {
          type: 'category',
          inverse: true,
          data: rows.map(function (row) { return row.name; }),
          axisTick: { show: false },
          axisLine: { show: false },
          axisLabel: { color: '#334155', width: 124, overflow: 'truncate' }
        },
        series: [
          {
            name: '报名人数',
            type: 'bar',
            barMaxWidth: 14,
            data: rows.map(function (row) { return row.reg; }),
            itemStyle: { color: '#14532d', borderRadius: [0, 3, 3, 0] },
            label: { show: true, position: 'right', color: '#334155', fontSize: 11 }
          },
          {
            name: '签到人数',
            type: 'bar',
            barMaxWidth: 14,
            data: rows.map(function (row) { return row.checkin; }),
            itemStyle: { color: '#e6a23c', borderRadius: [0, 3, 3, 0] },
            label: { show: true, position: 'right', color: '#92400e', fontSize: 11 }
          }
        ]
      },
      true
    );
    panelCharts.participation.resize();
  }

  function renderPanelBar(key, chartId, emptyId, data, color, seriesName) {
    const chartEl = document.getElementById(chartId);
    const emptyEl = document.getElementById(emptyId);
    if (!chartEl || !emptyEl) return;
    const cats = (data && data.categories) || [];
    const vals = (data && data.values) || [];
    const rows = cats
      .map(function (name, index) { return { name: String(name), value: Number(vals[index] || 0) }; })
      .filter(function (row) { return row.value > 0; })
      .sort(function (a, b) { return b.value - a.value; })
      .slice(0, 8);
    if (!rows.length) {
      chartEl.hidden = true;
      emptyEl.hidden = false;
      disposePanelChart(key);
      return;
    }
    chartEl.hidden = false;
    emptyEl.hidden = true;
    chartEl.style.height = Math.max(280, rows.length * 40 + 70) + 'px';
    if (!panelCharts[key]) panelCharts[key] = echarts.init(chartEl);
    panelCharts[key].setOption(
      {
        tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
        grid: { left: 132, right: 42, top: 18, bottom: 24 },
        xAxis: {
          type: 'value',
          axisLabel: { color: '#64748b' },
          splitLine: { lineStyle: { color: '#eef2f7' } }
        },
        yAxis: {
          type: 'category',
          inverse: true,
          data: rows.map(function (row) { return row.name; }),
          axisTick: { show: false },
          axisLine: { show: false },
          axisLabel: { color: '#334155', width: 116, overflow: 'truncate' }
        },
        series: [
          {
            name: seriesName,
            type: 'bar',
            barMaxWidth: 18,
            data: rows.map(function (row) { return row.value; }),
            itemStyle: { color: color, borderRadius: [0, 3, 3, 0] },
            label: { show: true, position: 'right', color: '#334155', fontSize: 11 }
          }
        ]
      },
      true
    );
    panelCharts[key].resize();
  }

  async function loadExtraCharts() {
    const safe = function (p) { return p.catch(function () { return null; }); };
    const results = await Promise.all([
      safe(SL.api.get('/admin/stats', { type: 'registration' })),
      safe(SL.api.get('/admin/stats', { type: 'checkin' })),
      safe(SL.api.get('/admin/stats', { type: 'run' })),
      safe(SL.api.get('/admin/stats', { type: 'fitness' }))
    ]);
    renderParticipationChart(results[0], results[1]);
    renderPanelBar('run', 'run-task-chart', 'run-task-empty', results[2], '#14532d', '通过记录');
    renderPanelBar('fitness', 'fitness-project-chart', 'fitness-project-empty', results[3], '#e6a23c', '合格人数');
  }

  /* ============ 数据加载 ============ */

  async function loadEvents() {
    try {
      state.events = SL.toList(await SL.api.get('/events', { page: 1, size: 100 }));
    } catch (e) {
      state.events = [];
    }
    renderEventOptions();
  }

  async function loadOverview() {
    try {
      state.overview = (await SL.api.get('/admin/stats/overview')) || {};
    } catch (e) {
      state.overview = {};
    }
    renderCards(state.overview);
  }

  async function loadDistribution() {
    const params = { type: 'registrationStatus' };
    if (state.selectedEventId) params.eventId = state.selectedEventId;
    state.loading = true;
    SL.setLoading(wrapEl, true);
    try {
      state.distribution = buildStatusDistribution(await SL.api.get('/admin/stats', params));
    } catch (e) {
      state.distribution = buildStatusDistribution(null);
    } finally {
      state.loading = false;
      SL.setLoading(wrapEl, false);
    }
    renderAll();
  }

  async function load() {
    SL.setLoading(page, true);
    try {
      await Promise.all([loadOverview(), loadDistribution(), loadExtraCharts()]);
    } finally {
      SL.setLoading(page, false);
    }
  }

  function bindControls() {
    document.querySelectorAll('[data-path]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        location.href = SL.ctx() + btn.getAttribute('data-path');
      });
    });

    refreshBtn.addEventListener('click', function () { load(); });

    eventSelect.addEventListener('change', function () {
      state.selectedEventId = eventSelect.value || '';
      loadDistribution();
    });

    modeGroup.querySelectorAll('[data-mode]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        state.mode = btn.getAttribute('data-mode') === 'count' ? 'count' : 'percent';
        modeGroup.querySelectorAll('[data-mode]').forEach(function (item) {
          const active = item === btn;
          item.classList.toggle('is-active', active);
          item.setAttribute('aria-pressed', active ? 'true' : 'false');
        });
        renderCenter();
      });
    });

    typeGroup.querySelectorAll('[data-type]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        state.chartType = btn.getAttribute('data-type') === 'bar' ? 'bar' : 'donut';
        typeGroup.querySelectorAll('[data-type]').forEach(function (item) {
          const active = item === btn;
          item.classList.toggle('is-active', active);
          item.setAttribute('aria-pressed', active ? 'true' : 'false');
        });
        modeGroup.hidden = state.chartType === 'bar';
        state.activeName = '';
        renderCenter();
        renderBreakdown();
        renderChart();
      });
    });

    exportBtn.addEventListener('click', function () {
      if (!state.distribution.hasData) return;
      const csv = toDistributionCsv(state.distribution);
      const date = new Date().toISOString().slice(0, 10);
      saveTextFile(csv, '报名状态分布_' + scopeLabel() + '_' + date + '.csv', 'text/csv;charset=utf-8');
    });
  }

  function bindResize() {
    if (typeof ResizeObserver !== 'undefined' && wrapEl) {
      const observer = new ResizeObserver(function () { applyCompactMode(); });
      observer.observe(wrapEl);
    }
    window.addEventListener('resize', function () {
      applyCompactMode();
      Object.keys(panelCharts).forEach(function (key) {
        if (panelCharts[key]) panelCharts[key].resize();
      });
    });
    window.addEventListener('beforeunload', function () {
      if (state.chart) {
        state.chart.dispose();
        state.chart = null;
      }
      Object.keys(panelCharts).forEach(function (key) { disposePanelChart(key); });
    });
  }

  bindControls();
  bindResize();
  state.compact = wrapEl.clientWidth < 520;
  centerEl.classList.toggle('status-distribution__center--compact', state.compact);
  renderCards({});
  renderAll();
  loadEvents().then(function () { return load(); });
})();
