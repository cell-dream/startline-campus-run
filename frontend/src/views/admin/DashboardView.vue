<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchStatsOverview } from '@/api/stats'
import { pickValue } from '@/utils/data'

defineOptions({ name: 'DashboardView' })

const router = useRouter()
const loading = ref(false)
const overview = ref({})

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

async function load() {
  loading.value = true
  try {
    const data = await fetchStatsOverview()
    overview.value = data || {}
  } catch {
    overview.value = {}
  } finally {
    loading.value = false
  }
}

onMounted(load)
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
      <template #header>说明</template>
      <ul class="todo-list">
        <li>指标来自 GET /api/admin/stats/overview，统计口径以后端返回为准。</li>
        <li>图表趋势与分布请前往「统计图表」页查看（ECharts）。</li>
      </ul>
    </el-card>
  </section>
</template>
