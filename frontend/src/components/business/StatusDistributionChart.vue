<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'
import { saveTextFile } from '@/utils/download'
import {
  buildDistributionSummary,
  buildStatusDistribution,
  findStatusItem,
  formatCount,
  toDistributionCsv
} from '@/utils/statusDistribution'

defineOptions({ name: 'StatusDistributionChart' })

const props = defineProps({
  data: { type: [Object, Array], default: null },
  loading: { type: Boolean, default: false },
  type: { type: String, default: 'registrationStatus' },
  title: { type: String, default: '报名状态分布' },
  height: { type: Number, default: 260 },
  clickable: { type: Boolean, default: false },
  showModeSwitch: { type: Boolean, default: true },
  events: { type: Array, default: () => [] },
  eventId: { type: [String, Number], default: '' },
  showEventFilter: { type: Boolean, default: false },
  showSummary: { type: Boolean, default: true },
  showBreakdown: { type: Boolean, default: true },
  showExport: { type: Boolean, default: false },
  expectedTotal: { type: Number, default: null }
})

const emit = defineEmits(['select', 'update:eventId'])

const mode = ref('percent')
const chartType = ref('donut')
const activeName = ref('')
const compact = ref(false)
const wrapRef = ref(null)
const chartRef = ref(null)
let chart = null
let resizeObserver = null

const distribution = computed(() => buildStatusDistribution(props.data, { type: props.type }))
const summary = computed(() => buildDistributionSummary(distribution.value))
const activeItem = computed(() =>
  activeName.value ? findStatusItem(distribution.value, activeName.value) : null
)
const scopeLabel = computed(
  () =>
    props.events.find((event) => String(event.id) === String(props.eventId))?.name || '全部赛事'
)
const totalMismatch = computed(
  () =>
    props.expectedTotal !== null &&
    !props.eventId &&
    props.expectedTotal !== distribution.value.total
)

const summaryCards = computed(() => [
  {
    label: '报名总数',
    value: formatCount(summary.value.total),
    sub: '全部状态合计',
    tone: 'primary'
  },
  {
    label: '审核通过率',
    value: `${summary.value.approvedRate.toFixed(1)}%`,
    sub: `${formatCount(summary.value.approvedCount)} 条已通过`,
    tone: 'success'
  },
  {
    label: '待审核',
    value: formatCount(summary.value.pendingCount),
    sub: `占比 ${summary.value.pendingPercent.toFixed(1)}%`,
    tone: 'warning'
  },
  {
    label: '驳回 / 退赛',
    value: formatCount(summary.value.abnormalCount),
    sub: `驳回 ${formatCount(summary.value.rejectedCount)} · 退赛 ${formatCount(summary.value.withdrawnCount)}`,
    tone: 'danger'
  }
])

const centerLabel = computed(() => activeItem.value?.name || '报名总数')
const centerPrimary = computed(() => {
  const percent = activeItem.value ? activeItem.value.percent : 100
  return mode.value === 'percent' ? `${percent.toFixed(1)}%` : formatCount(activeItem.value ? activeItem.value.value : distribution.value.total)
})
const centerSecondary = computed(() => {
  if (activeItem.value) {
    return mode.value === 'percent'
      ? `${formatCount(activeItem.value.value)} 条`
      : `${activeItem.value.percent.toFixed(1)}%`
  }
  return mode.value === 'percent'
    ? `${formatCount(distribution.value.total)} 条 · ${distribution.value.items.length} 类状态`
    : '全部状态'
})

function escapeHtml(value) {
  return String(value ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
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
    formatter: (params) => {
      const item = findStatusItem(distribution.value, params.name)
      const percent = item ? item.percent : Number(params.percent) || 0
      const color = item?.color || params.color
      return (
        `<div style="min-width:148px">` +
        `<div style="margin-bottom:6px"><span style="display:inline-block;width:8px;height:8px;` +
        `border-radius:50%;background:${escapeHtml(color)};margin-right:6px"></span>` +
        `<strong>${escapeHtml(params.name)}</strong></div>` +
        `<div style="color:#475569">数量：<strong>${formatCount(item?.value ?? params.value)}</strong> 条</div>` +
        `<div style="color:#475569">占比：<strong>${percent.toFixed(1)}%</strong></div>` +
        `<div style="color:#94a3b8;margin-top:4px">${escapeHtml(scopeLabel.value)} · 总数 ${formatCount(distribution.value.total)} 条</div>` +
        `</div>`
      )
    }
  }
}

function buildDonutOption() {
  const isCompact = compact.value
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
      formatter: (name) => {
        const item = findStatusItem(distribution.value, name)
        if (!item) {
          return name
        }
        return `{name|${escapeHtml(name)}} {value|${formatCount(item.value)}} {percent|${item.percent.toFixed(1)}%}`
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
        name: props.title,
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
        data: distribution.value.seriesData
      }
    ]
  }
}

function buildBarOption() {
  const items = distribution.value.items
  return {
    tooltip: tooltipConfig(),
    grid: { left: 68, right: 110, top: 8, bottom: 8 },
    xAxis: { type: 'value', show: false, max: 'dataMax' },
    yAxis: {
      type: 'category',
      inverse: true,
      data: items.map((item) => item.name),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#334155', fontSize: 12, fontWeight: 600 }
    },
    series: [
      {
        name: props.title,
        type: 'bar',
        barMaxWidth: 18,
        showBackground: true,
        backgroundStyle: { color: '#f1f5f9', borderRadius: 4 },
        data: items.map((item) => ({
          name: item.name,
          value: item.value,
          code: item.code,
          percent: item.percent,
          itemStyle: { color: item.color, borderRadius: [0, 4, 4, 0] }
        })),
        label: {
          show: true,
          position: 'right',
          formatter: (params) => {
            const item = items[params.dataIndex]
            return `${formatCount(item.value)} 条 · ${item.percent.toFixed(1)}%`
          },
          color: '#334155',
          fontSize: 11,
          fontWeight: 600
        },
        emphasis: { focus: 'self', itemStyle: { opacity: 0.85 } }
      }
    ]
  }
}

function renderChart() {
  if (!distribution.value.hasData) {
    if (chart) {
      chart.dispose()
      chart = null
    }
    return
  }
  if (!chart && chartRef.value) {
    chart = echarts.init(chartRef.value)
    chart.on('mouseover', (params) => {
      if (params.componentType === 'series' || params.componentType === 'legend') {
        activeName.value = params.name || ''
      }
    })
    chart.on('mouseout', (params) => {
      if (params.componentType === 'series' || params.componentType === 'legend') {
        activeName.value = ''
      }
    })
    chart.on('globalout', () => {
      activeName.value = ''
    })
    chart.on('click', (params) => {
      if (params.componentType !== 'series' || !props.clickable) {
        return
      }
      selectItem(findStatusItem(distribution.value, params.name))
    })
  }
  if (!chart) {
    return
  }
  chart.setOption(chartType.value === 'bar' ? buildBarOption() : buildDonutOption(), true)
  chart.resize()
}

function selectItem(item) {
  if (props.clickable && item) {
    emit('select', { ...item, eventId: props.eventId || null })
  }
}

function handleEventChange(value) {
  emit('update:eventId', value ?? '')
}

function handleExport() {
  const csv = toDistributionCsv(distribution.value, { scope: scopeLabel.value })
  const date = new Date().toISOString().slice(0, 10)
  saveTextFile(csv, `报名状态分布_${scopeLabel.value}_${date}.csv`, 'text/csv;charset=utf-8')
}

function handleResize() {
  if (!wrapRef.value) {
    return
  }
  const nextCompact = wrapRef.value.clientWidth < 520
  if (nextCompact !== compact.value) {
    compact.value = nextCompact
    renderChart()
  } else if (chart) {
    chart.resize()
  }
}

watch(
  [distribution, chartType],
  async () => {
    activeName.value = ''
    await nextTick()
    renderChart()
  },
  { deep: true }
)

onMounted(async () => {
  await nextTick()
  if (wrapRef.value) {
    compact.value = wrapRef.value.clientWidth < 520
  }
  renderChart()
  if (typeof ResizeObserver !== 'undefined' && wrapRef.value) {
    resizeObserver = new ResizeObserver(handleResize)
    resizeObserver.observe(wrapRef.value)
  }
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  if (resizeObserver) {
    resizeObserver.disconnect()
    resizeObserver = null
  }
  window.removeEventListener('resize', handleResize)
  if (chart) {
    chart.dispose()
    chart = null
  }
})
</script>

<template>
  <el-card shadow="never" class="status-distribution-card">
    <template #header>
      <div class="status-distribution-card__header">
        <span>{{ title }}</span>
        <div class="status-distribution-card__tools">
          <el-select
            v-if="showEventFilter"
            :model-value="eventId"
            placeholder="全部赛事"
            clearable
            size="small"
            class="status-distribution-card__select"
            @update:model-value="handleEventChange"
          >
            <el-option
              v-for="event in events"
              :key="event.id"
              :label="event.name"
              :value="event.id"
            />
          </el-select>
          <el-radio-group v-if="showModeSwitch && chartType === 'donut'" v-model="mode" size="small">
            <el-radio-button value="percent">占比</el-radio-button>
            <el-radio-button value="count">数量</el-radio-button>
          </el-radio-group>
          <el-radio-group v-model="chartType" size="small">
            <el-radio-button value="donut">环形图</el-radio-button>
            <el-radio-button value="bar">条形图</el-radio-button>
          </el-radio-group>
          <el-button v-if="showExport" size="small" :disabled="!distribution.hasData" @click="handleExport">
            导出 CSV
          </el-button>
        </div>
      </div>
    </template>

    <div v-if="showSummary" class="status-summary-grid">
      <div
        v-for="card in summaryCards"
        :key="card.label"
        class="status-summary-card"
        :class="`status-summary-card--${card.tone}`"
      >
        <span class="status-summary-card__label">{{ card.label }}</span>
        <strong class="status-summary-card__value">{{ card.value }}</strong>
        <span class="status-summary-card__sub">{{ card.sub }}</span>
      </div>
    </div>

    <div
      ref="wrapRef"
      v-loading="loading"
      class="status-distribution"
      :style="{ height: `${height}px` }"
    >
      <template v-if="distribution.hasData">
        <div ref="chartRef" class="status-distribution__chart" />
        <div
          v-if="chartType === 'donut'"
          class="status-distribution__center"
          :class="{ 'status-distribution__center--compact': compact }"
        >
          <span class="status-distribution__label">{{ centerLabel }}</span>
          <strong class="status-distribution__value">{{ centerPrimary }}</strong>
          <span class="status-distribution__sub">{{ centerSecondary }}</span>
        </div>
      </template>
      <el-empty
        v-if="!loading && !distribution.hasData"
        description="暂无报名状态统计"
        :image-size="60"
      />
    </div>

    <div v-if="showBreakdown && distribution.hasData" class="status-breakdown">
      <button
        v-for="item in distribution.items"
        :key="item.name"
        type="button"
        class="status-breakdown__row"
        :class="{ 'is-active': activeName === item.name, 'is-clickable': clickable }"
        @mouseenter="activeName = item.name"
        @mouseleave="activeName = ''"
        @click="selectItem(item)"
      >
        <span class="status-breakdown__dot" :style="{ background: item.color }" />
        <span class="status-breakdown__name">{{ item.name }}</span>
        <span class="status-breakdown__track">
          <span
            class="status-breakdown__fill"
            :style="{ width: `${item.percent}%`, background: item.color }"
          />
        </span>
        <span class="status-breakdown__value">{{ formatCount(item.value) }} 条</span>
        <span class="status-breakdown__percent">{{ item.percent.toFixed(1) }}%</span>
      </button>
    </div>

    <p v-if="totalMismatch" class="status-distribution__warning">
      分布合计 {{ formatCount(distribution.total) }} 与概览报名总数
      {{ formatCount(expectedTotal) }} 不一致，请检查报名状态字段。
    </p>
  </el-card>
</template>

<style scoped lang="scss">
.status-distribution-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  font-weight: 600;
}

.status-distribution-card__tools {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-weight: 400;
}

.status-distribution-card__select {
  width: 180px;
}

.status-summary-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;

  @media (max-width: 760px) {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.status-summary-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  border: 1px solid var(--sl-color-border);
  border-left: 3px solid var(--sl-color-primary);
  border-radius: var(--sl-radius-md);
  background: #f8fafc;

  &--success {
    border-left-color: var(--sl-color-success);
  }

  &--warning {
    border-left-color: var(--sl-color-warning);
  }

  &--danger {
    border-left-color: var(--sl-color-danger);
  }
}

.status-summary-card__label {
  font-size: 12px;
  color: var(--sl-color-text-secondary);
}

.status-summary-card__value {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.2;
  color: var(--sl-color-text);
}

.status-summary-card__sub {
  font-size: 11px;
  color: var(--sl-color-text-secondary);
}

.status-distribution {
  position: relative;
  width: 100%;
}

.status-distribution__chart {
  width: 100%;
  height: 100%;
}

.status-distribution__center {
  position: absolute;
  top: 50%;
  left: 30%;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  transform: translate(-50%, -50%);
  pointer-events: none;
  white-space: nowrap;

  &--compact {
    top: 42%;
    left: 50%;
  }
}

.status-distribution__label {
  font-size: 12px;
  color: var(--sl-color-text-secondary);
}

.status-distribution__value {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.25;
  color: var(--sl-color-text);
}

.status-distribution__sub {
  font-size: 11px;
  color: var(--sl-color-text-secondary);
}

.status-breakdown {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--sl-color-border);
}

.status-breakdown__row {
  display: grid;
  grid-template-columns: 10px 72px 1fr 72px 58px;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 5px 8px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  text-align: left;
  cursor: default;
  transition: background-color 0.15s ease;

  &:hover,
  &.is-active {
    background: #f1f5f9;
  }

  &.is-clickable {
    cursor: pointer;
  }
}

.status-breakdown__dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}

.status-breakdown__name {
  font-size: 12px;
  color: var(--sl-color-text);
}

.status-breakdown__track {
  height: 7px;
  border-radius: 4px;
  background: #f1f5f9;
  overflow: hidden;
}

.status-breakdown__fill {
  display: block;
  height: 100%;
  border-radius: 4px;
  transition: width 0.35s ease;
}

.status-breakdown__value,
.status-breakdown__percent {
  font-size: 12px;
  text-align: right;
  color: var(--sl-color-text-secondary);
  font-variant-numeric: tabular-nums;
}

.status-breakdown__percent {
  font-weight: 600;
  color: var(--sl-color-text);
}

.status-distribution__warning {
  margin: 12px 0 0;
  padding: 8px 10px;
  border-radius: 6px;
  background: #fef2f2;
  color: #b91c1c;
  font-size: 12px;
}
</style>
