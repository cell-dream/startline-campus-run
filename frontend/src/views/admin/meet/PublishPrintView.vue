<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import RankTable from '@/components/business/RankTable.vue'
import { fetchEvents } from '@/api/event'
import { fetchAwards, fetchMeetItems, fetchMeetResults } from '@/api/meet'
import { compactParams, toList } from '@/utils/data'
import { printPage } from '@/utils/print'

defineOptions({ name: 'PublishPrintView' })

const router = useRouter()
const activeTab = ref('results')
const events = ref([])
const eventId = ref(null)
const items = ref([])
const itemId = ref('')
const rows = ref([])
const loading = ref(false)

const eventOptions = computed(() => {
  const meetEvents = events.value.filter((item) => Number(item.type) === 2)
  return meetEvents.length > 0 ? meetEvents : events.value
})

async function loadEvents() {
  try {
    events.value = toList(await fetchEvents({ page: 1, size: 100 }))
    if (!eventId.value && eventOptions.value.length > 0) {
      eventId.value = eventOptions.value[0].id
    }
  } catch {
    events.value = []
  }
}

async function loadItems() {
  if (!eventId.value) {
    items.value = []
    return
  }
  try {
    items.value = toList(await fetchMeetItems({ eventId: eventId.value }))
  } catch {
    items.value = []
  }
}

async function loadData() {
  if (!eventId.value) {
    rows.value = []
    return
  }
  loading.value = true
  try {
    if (activeTab.value === 'awards') {
      const data = await fetchAwards({ eventId: eventId.value })
      rows.value = toList(data)
    } else {
      const data = await fetchMeetResults(compactParams({ eventId: eventId.value, itemId: itemId.value }))
      rows.value = toList(data)
    }
  } catch {
    rows.value = []
  } finally {
    loading.value = false
  }
}

async function handlePrint() {
  await printPage()
}

function openPrintPage() {
  if (!eventId.value) {
    ElMessage.warning('请先选择运动会')
    return
  }
  router.push({
    path: '/meet/publish/print',
    query: compactParams({
      eventId: eventId.value,
      itemId: itemId.value,
      type: activeTab.value
    })
  })
}

watch(eventId, async () => {
  itemId.value = ''
  await loadItems()
  await loadData()
})

watch([activeTab, itemId], loadData)

onMounted(async () => {
  await loadEvents()
  if (eventId.value) {
    await loadItems()
    await loadData()
  }
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">成绩公示与获奖公示</h2>
      <div class="page-toolbar">
        <el-button type="primary" plain @click="handlePrint">打印当前页</el-button>
        <el-button type="success" @click="openPrintPage">打开打印页</el-button>
      </div>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-select v-model="eventId" placeholder="选择运动会" style="width: 220px">
          <el-option
            v-for="item in eventOptions"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
        <el-select
          v-if="activeTab === 'results'"
          v-model="itemId"
          placeholder="全部项目"
          clearable
          style="width: 180px"
        >
          <el-option v-for="item in items" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </div>
      <el-tabs v-model="activeTab">
        <el-tab-pane label="成绩公示" name="results">
          <RankTable kind="meet" :rows="rows" :loading="loading" />
        </el-tab-pane>
        <el-tab-pane label="获奖公示" name="awards">
          <RankTable kind="meet" :rows="rows" :loading="loading" />
        </el-tab-pane>
      </el-tabs>
      <p class="muted" style="margin-top: 10px">
        公示数据由后端缓存（成绩变更后失效）；打印页使用独立布局（隐藏导航、分页控制、页脚标注生成时间）。
      </p>
    </el-card>
  </section>
</template>
