<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'
import { fetchEvents } from '@/api/event'
import { fetchStatsData } from '@/api/stats'
import { toList } from '@/utils/data'

defineOptions({ name: 'StatsView' })

const typeOptions = [
  { value: 'registration', label: '报名统计' },
  { value: 'checkin', label: '签到统计' },
  { value: 'run', label: '长跑完成统计' },
  { value: 'fitness', label: '体测合格统计' },
  { value: 'survey', label: '问卷分布' }
]

const type = ref('registration')
const eventId = ref('')
const events = ref([])
const loading = ref(false)
const hasData = ref(false)
const chartRef = ref(null)
const chartData = ref({ categories: [], values: [] })

let chart = null

const currentLabel = computed(
  () => typeOptions.find((item) => item.value === type.value)?.label || '统计'
)

function normalize(data) {
  if (!data) {
    return { categories: [], values: [] }
  }
  if (Array.isArray(data.categories) && Array.isArray(data.values)) {
    return {
      categories: data.categories.map((item) => String(item)),
      values: data.values.map((item) => Number(item) || 0)
    }
  }
  let rows = []
  if (Array.isArray(data)) {
    rows = data
  } else if (Array.isArray(data.list)) {
    rows = data.list
  } else if (Array.isArray(data.items)) {
    rows = data.items
  }
  return {
    categories: rows.map((item) => String(item.name ?? item.label ?? item.key ?? '')),
    values: rows.map((item) => Number(item.value ?? item.count ?? item.total ?? 0) || 0)
  }
}

async function renderChart() {
  const data = chartData.value
  hasData.value = data.categories.length > 0
  if (!hasData.value) {
    return
  }
  await nextTick()
  if (!chart && chartRef.value) {
    chart = echarts.init(chartRef.value)
  }
  if (!chart) {
    return
  }
  chart.setOption(
    {
      tooltip: { trigger: 'axis' },
      grid: { left: 48, right: 24, top: 32, bottom: 44 },
      xAxis: {
        type: 'category',
        data: data.categories,
        axisLabel: { color: '#64748b' }
      },
      yAxis: {
        type: 'value',
        axisLabel: { color: '#64748b' },
        splitLine: { lineStyle: { color: '#e2e8f0' } }
      },
      series: [
        {
          name: currentLabel.value,
          type: 'bar',
          data: data.values,
          barMaxWidth: 36,
          itemStyle: { color: '#14532d', borderRadius: [4, 4, 0, 0] }
        }
      ]
    },
    true
  )
  chart.resize()
}

async function load() {
  loading.value = true
  try {
    const params = { type: type.value }
    if (eventId.value) {
      params.eventId = eventId.value
    }
    const data = await fetchStatsData(params)
    chartData.value = normalize(data)
  } catch {
    chartData.value = { categories: [], values: [] }
  } finally {
    loading.value = false
  }
  await nextTick()
  await renderChart()
}

async function loadEvents() {
  try {
    events.value = toList(await fetchEvents({ page: 1, size: 100 }))
  } catch {
    events.value = []
  }
}

function handleResize() {
  if (chart) {
    chart.resize()
  }
}

watch([type, eventId], load)

onMounted(async () => {
  window.addEventListener('resize', handleResize)
  await loadEvents()
  await load()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  if (chart) {
    chart.dispose()
    chart = null
  }
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">统计图表</h2>
      <span class="page-sub">统计口径以后端返回为准，切换维度复用同一 ECharts 实例</span>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-select v-model="type" style="width: 180px">
          <el-option
            v-for="item in typeOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select v-model="eventId" placeholder="全部赛事" clearable style="width: 240px">
          <el-option v-for="item in events" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-button type="primary" :loading="loading" @click="load">刷新</el-button>
      </div>
      <div v-loading="loading">
        <div v-show="hasData" ref="chartRef" class="chart-box" />
        <el-empty v-if="!loading && !hasData" description="暂无统计数据" />
      </div>
    </el-card>
  </section>
</template>
