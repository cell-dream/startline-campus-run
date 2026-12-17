<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import RankTable from '@/components/business/RankTable.vue'
import { fetchEventDetail } from '@/api/event'
import { fetchAwards, fetchMeetResults } from '@/api/meet'
import { toList } from '@/utils/data'
import { formatDateTime } from '@/utils/format'
import { printPage } from '@/utils/print'

defineOptions({ name: 'ResultPrintView' })

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const eventInfo = ref(null)
const rows = ref([])
const generatedAt = ref(new Date())

const type = computed(() => (route.query.type === 'awards' ? 'awards' : 'results'))
const eventId = computed(() => (typeof route.query.eventId === 'string' ? route.query.eventId : ''))
const itemId = computed(() => (typeof route.query.itemId === 'string' ? route.query.itemId : ''))

const sheetTitle = computed(() => (type.value === 'awards' ? '获奖名单公示' : '比赛成绩公示'))
const subTitle = computed(() => {
  const name = eventInfo.value?.name || ''
  return name ? `StartLine · ${name}` : 'StartLine 校园体育综合服务平台'
})

async function load() {
  if (!eventId.value) {
    return
  }
  loading.value = true
  try {
    const params = { eventId: eventId.value }
    if (itemId.value) {
      params.itemId = itemId.value
    }
    const dataPromise =
      type.value === 'awards' ? fetchAwards(params) : fetchMeetResults(params)
    const [detail, data] = await Promise.all([
      fetchEventDetail(eventId.value).catch(() => null),
      dataPromise.catch(() => null)
    ])
    const info = detail?.event || detail || null
    eventInfo.value = info
    rows.value = toList(data)
  } finally {
    loading.value = false
  }
}

async function handlePrint() {
  await printPage()
}

onMounted(load)
</script>

<template>
  <div class="print-page">
    <div class="print-toolbar no-print">
      <el-button @click="router.push('/meet/publish')">返回公示页</el-button>
      <el-button type="primary" :disabled="!eventId" @click="handlePrint">打印</el-button>
    </div>

    <el-empty v-if="!eventId" description="缺少赛事参数，请从成绩公示页进入">
      <el-button type="primary" @click="router.push('/meet/publish')">前往成绩公示页</el-button>
    </el-empty>

    <div v-else v-loading="loading" class="print-sheet">
      <h1 class="print-sheet__title">{{ sheetTitle }}</h1>
      <p class="print-sheet__sub">{{ subTitle }}</p>
      <RankTable kind="meet" :rows="rows" :loading="loading" />
      <div class="print-footer">
        生成时间：{{ formatDateTime(generatedAt, true) }} · StartLine 校园体育综合服务平台
      </div>
    </div>
  </div>
</template>
