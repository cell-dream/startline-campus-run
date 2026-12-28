<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { fetchStatsData, fetchStatsOverview } from '@/api/stats'
import { pickValue } from '@/utils/data'

defineOptions({ name: 'DashboardView' })

const STATUS_COLORS = {
  待审核: '#e6a23c',
  已通过: '#16a34a',
  已驳回: '#dc2626',
  已退赛: '#94a3b8'
}

const router = useRouter()
const loading = ref(false)
const overview = ref({})
const statusDistribution = ref({ categories: [], values: [] })
const chartRef = ref(null)
let statusChart = null

const cards = computed(() => {
  const source = overview.value || {}
  const items = [
    {
      label: '进行中赛事',
      value: pickValue(source, ['activeEventCount', 'activeEvents', 'publishedEventCount', 'eventCount'])
    },
    {
      label: '报名总数',
      value: pickValue(source, [
        'registrationTotal',
        'registrationCount',
        'totalRegistrations',
        'registeredCount'
      ])
    },
    {
      label: '待审核报名',
      value: pickValue(source, [
        'pendingRegistrationCount',
        'pendingRegistrations',
        'pendingReviewCount'
      ]),
      warn: true
    },
    {
      label: '待审核跑步记录',
      value: pickValue(source, [
        'pendingRunRecordCount',
        'pendingRunRecords',
        'pendingRecordCount'
      ]),
      warn: true
    },
    {
      label: '待审核补测资格',
      value: pickValue(source, [
        'pendingEligibilityCount',
        'pendingEligibility',
        'eligibilityPendingCount'
      ]),
      warn: true
    },
    {
      label: '当前在线',
      value: pickValue(source, ['onlineUsers', 'onlineCount'])
    }
  ]
  return items.map((item) => ({ ...item, value: item.value ?? '—' }))
})

const quickLinks = [
  { label: '报名审核', path: '/admin/registrations' },
  { label: '赛事管理', path: '/admin/events' },
  { label: '学生管理', path: '/admin/students' },
  { label: '记录审核', path: '/admin/run/records' },
  { label: '异常检测', path: '/admin/run/anomalies' },
  { label: '赛程编排', path: '/admin/meet/schedule' },
  { label: '成绩公示', path: '/meet/publish' },
  { label: '补测资格审核', path: '/admin/fitness/eligibility' },
  { label: '统计图表', path: '/admin/stats' }
]

const statusTotal = computed(() =>
  statusDistribution.value.values.reduce((sum, value) => sum + (Number(value) || 0), 0)
)
const hasStatusData = computed(() => statusDistribution.value.categories.length > 0)

function normalizeStatus(data) {
  if (!data) {
    return { categories: [], values: [] }
  }
  if (Array.isArray(data.categories) && Array.isArray(data.values)) {
    return {
      categories: data.categories.map((item) => String(item)),
      values: data.values.map((item) => Number(item) || 0)
    }
  }
  const rows = Array.isArray(data) ? data : Array.isArray(data.list) ? data.list : []
  return {
    categories: rows.map((item) => String(item.name ?? item.label ?? item.key ?? '')),
    values: rows.map((item) => Number(item.value ?? item.count ?? item.total ?? 0) || 0)
  }
}

async function renderStatusChart() {
  if (!hasStatusData.value) {
    if (statusChart) {
      statusChart.dispose()
      statusChart = null
    }
    return
  }
  await nextTick()
  if (!statusChart && chartRef.value) {
    statusChart = echarts.init(chartRef.value)
  }
  if (!statusChart) {
    return
  }
  const { categories, values } = statusDistribution.value
  statusChart.setOption(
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
          data: categories.map((name, index) => ({
            name,
            value: values[index],
            itemStyle: { color: STATUS_COLORS[name] || '#94a3b8' }
          }))
        }
      ]
    },
    true
  )
  statusChart.resize()
}

function handleStatusResize() {
  if (statusChart) {
    statusChart.resize()
  }
}

async function load() {
  loading.value = true
  try {
    const [overviewResult, statusResult] = await Promise.allSettled([
      fetchStatsOverview(),
      fetchStatsData({ type: 'registrationStatus' })
    ])
    overview.value = overviewResult.status === 'fulfilled' ? overviewResult.value || {} : {}
    statusDistribution.value =
      statusResult.status === 'fulfilled'
        ? normalizeStatus(statusResult.value)
        : { categories: [], values: [] }
  } finally {
    loading.value = false
  }
  await renderStatusChart()
}

onMounted(async () => {
  window.addEventListener('resize', handleStatusResize)
  await load()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleStatusResize)
  if (statusChart) {
    statusChart.dispose()
    statusChart = null
  }
})
</script>

<template>
  <section v-loading="loading" class="page">
    <div class="page-header">
      <h2 class="page-title">后台看板</h2>
      <el-button @click="load">刷新指标</el-button>
    </div>
    <div class="stat-grid">
      <div v-for="card in cards" :key="card.label" class="stat-card">
        <div class="stat-card__label">{{ card.label }}</div>
        <div class="stat-card__value" :class="{ 'stat-card__value--warn': card.warn }">
          {{ card.value }}
        </div>
      </div>
    </div>
    <el-card shadow="never">
      <template #header>快捷入口</template>
      <div class="quick-grid">
        <button
          v-for="link in quickLinks"
          :key="link.path"
          type="button"
          class="quick-link"
          @click="router.push(link.path)"
        >
          {{ link.label }}
        </button>
      </div>
    </el-card>
    <el-card shadow="never">
      <template #header>报名状态分布</template>
      <div v-loading="loading" class="status-chart-wrap">
        <div v-show="hasStatusData" ref="chartRef" class="status-chart" />
        <div v-if="hasStatusData" class="status-chart__center">
          <span>报名总数</span>
          <strong>{{ statusTotal }}</strong>
        </div>
        <el-empty v-if="!loading && !hasStatusData" description="暂无报名状态统计" :image-size="60" />
      </div>
    </el-card>
    <el-card shadow="never">
      <template #header>说明</template>
      <ul class="todo-list">
        <li>指标来自 GET /api/admin/stats/overview，统计口径以后端返回为准。</li>
        <li>图表趋势与分布请前往「统计图表」页查看（ECharts）。</li>
      </ul>
    </el-card>
  </section>
</template>

<style scoped lang="scss">
.status-chart-wrap {
  position: relative;
  height: 260px;
}

.status-chart {
  width: 100%;
  height: 100%;
}

.status-chart__center {
  position: absolute;
  top: 50%;
  left: 36%;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  transform: translate(-50%, -50%);
  pointer-events: none;

  span {
    font-size: 12px;
    color: var(--sl-color-text-secondary);
  }

  strong {
    font-size: 24px;
    font-weight: 700;
    line-height: 1.2;
    color: var(--sl-color-text);
  }
}
</style>
