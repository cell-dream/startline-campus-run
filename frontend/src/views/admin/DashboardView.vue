<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import StatusDistributionChart from '@/components/business/StatusDistributionChart.vue'
import { fetchStatsData, fetchStatsOverview } from '@/api/stats'
import { fetchEvents } from '@/api/event'
import { pickValue, toList } from '@/utils/data'

defineOptions({ name: 'DashboardView' })

const router = useRouter()
const loading = ref(false)
const overview = ref({})
const statusDistribution = ref(null)
const events = ref([])
const selectedEventId = ref('')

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

const expectedTotal = computed(() => {
  const value = pickValue(overview.value || {}, [
    'registrationTotal',
    'registrationCount',
    'totalRegistrations',
    'registeredCount'
  ])
  return value === undefined || value === null ? null : Number(value)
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

async function loadDistribution() {
  loading.value = true
  try {
    const params = { type: 'registrationStatus' }
    if (selectedEventId.value) {
      params.eventId = selectedEventId.value
    }
    statusDistribution.value = await fetchStatsData(params)
  } catch {
    statusDistribution.value = null
  } finally {
    loading.value = false
  }
}

async function loadOverview() {
  try {
    overview.value = (await fetchStatsOverview()) || {}
  } catch {
    overview.value = {}
  }
}

async function loadEvents() {
  try {
    events.value = toList(await fetchEvents({ page: 1, size: 100 }))
  } catch {
    events.value = []
  }
}

async function load() {
  loading.value = true
  try {
    await Promise.all([loadOverview(), loadDistribution()])
  } finally {
    loading.value = false
  }
}

function handleStatusSelect(item) {
  if (item.code === null || item.code === undefined) {
    return
  }
  const query = { status: String(item.code) }
  if (item.eventId) {
    query.eventId = String(item.eventId)
  }
  router.push({ path: '/admin/registrations', query })
}

watch(selectedEventId, loadDistribution)

onMounted(async () => {
  await loadEvents()
  await load()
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
    <StatusDistributionChart
      :data="statusDistribution"
      :loading="loading"
      :events="events"
      :event-id="selectedEventId"
      :expected-total="expectedTotal"
      show-event-filter
      show-export
      clickable
      @update:event-id="selectedEventId = $event"
      @select="handleStatusSelect"
    />
    <el-card shadow="never">
      <template #header>说明</template>
      <ul class="todo-list">
        <li>指标来自 GET /api/admin/stats/overview，统计口径以后端返回为准。</li>
        <li>
          报名状态分布来自 GET /api/admin/stats?type=registrationStatus（支持按 eventId
          筛选）；按状态字典补齐 0 值状态，占比保留 1 位小数，点击扇区或明细可筛选对应状态的报名记录。
        </li>
        <li>图表趋势与分布请前往「统计图表」页查看（ECharts）。</li>
      </ul>
    </el-card>
  </section>
</template>
