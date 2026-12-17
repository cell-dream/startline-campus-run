<script setup>
import { onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import RankTable from '@/components/business/RankTable.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { fetchEvents } from '@/api/event'
import { exportResults, fetchMyResults, fetchResults } from '@/api/result'
import { useUserStore } from '@/stores/user'
import { toList } from '@/utils/data'
import { saveBlobResponse } from '@/utils/download'
import { formatPace, formatRaceTime } from '@/utils/format'

defineOptions({ name: 'ResultView' })

const user = useUserStore()
const activeTab = ref('my')

const myLoading = ref(false)
const myRows = ref([])

const events = ref([])
const eventId = ref(null)
const boardLoading = ref(false)
const boardRows = ref([])

async function loadMy() {
  myLoading.value = true
  try {
    const data = await fetchMyResults({})
    myRows.value = toList(data)
  } catch {
    myRows.value = []
  } finally {
    myLoading.value = false
  }
}

async function loadEvents() {
  try {
    const data = await fetchEvents({ page: 1, size: 100 })
    events.value = toList(data)
    if (!eventId.value && events.value.length > 0) {
      eventId.value = events.value[0].id
    }
  } catch {
    events.value = []
  }
}

async function loadBoard() {
  if (!eventId.value) {
    boardRows.value = []
    return
  }
  boardLoading.value = true
  try {
    const data = await fetchResults({ eventId: eventId.value })
    boardRows.value = toList(data)
  } catch {
    boardRows.value = []
  } finally {
    boardLoading.value = false
  }
}

async function handleExport() {
  if (!eventId.value) {
    ElMessage.warning('请先选择赛事')
    return
  }
  try {
    const response = await exportResults({ eventId: eventId.value })
    saveBlobResponse(response, '成绩榜.csv')
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

watch(eventId, () => {
  loadBoard()
})

watch(activeTab, (value) => {
  if (value === 'board' && boardRows.value.length === 0) {
    loadBoard()
  }
})

onMounted(async () => {
  await Promise.all([loadMy(), loadEvents()])
  if (eventId.value) {
    await loadBoard()
  }
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">成绩查询</h2>
    </div>
    <el-card shadow="never">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="我的成绩" name="my">
          <BaseTable :data="myRows" :loading="myLoading" empty-text="暂无个人成绩">
            <el-table-column prop="eventName" label="赛事" min-width="160" />
            <el-table-column prop="groupName" label="组别" min-width="120" />
            <el-table-column label="芯片成绩" width="110" align="right">
              <template #default="{ row }">{{ formatRaceTime(row.chipTime) }}</template>
            </el-table-column>
            <el-table-column label="枪声成绩" width="110" align="right">
              <template #default="{ row }">{{ formatRaceTime(row.gunTime) }}</template>
            </el-table-column>
            <el-table-column label="配速" width="100" align="right">
              <template #default="{ row }">{{ formatPace(row.paceSeconds) }}</template>
            </el-table-column>
            <el-table-column prop="rankOverall" label="总排名" width="90" align="center" />
            <el-table-column prop="rankGroup" label="组别排名" width="90" align="center" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <StatusTag type="resultStatus" :value="row.status" />
              </template>
            </el-table-column>
            <el-table-column label="公示" width="90">
              <template #default="{ row }">
                <StatusTag type="published" :value="row.published" />
              </template>
            </el-table-column>
          </BaseTable>
        </el-tab-pane>
        <el-tab-pane label="赛事成绩榜" name="board">
          <div class="filter-bar">
            <el-select v-model="eventId" placeholder="选择赛事" style="width: 260px">
              <el-option
                v-for="item in events"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
            <el-button @click="loadBoard">刷新</el-button>
            <el-button v-if="user.isAdmin" type="primary" plain @click="handleExport">
              导出成绩榜
            </el-button>
          </div>
          <RankTable kind="road" :rows="boardRows" :loading="boardLoading" />
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </section>
</template>
