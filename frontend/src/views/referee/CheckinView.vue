<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { fetchEvents } from '@/api/event'
import { checkin, fetchCheckins } from '@/api/referee'
import { EVENT_TYPE } from '@/constants/dictionary'
import { compactParams, toList } from '@/utils/data'
import { formatDateTime } from '@/utils/format'

defineOptions({ name: 'CheckinView' })

const events = ref([])
const eventId = ref(null)
const keyword = ref('')
const loading = ref(false)
const rows = ref([])
const inputRef = ref(null)

const checkedCount = computed(
  () => rows.value.filter((item) => Number(item.checkinStatus ?? item.status) === 1).length
)

async function loadEvents() {
  try {
    const data = await fetchEvents({
      page: 1,
      size: 100,
      type: EVENT_TYPE.ROAD_RACE,
      status: 1
    })
    events.value = toList(data)
    if (!eventId.value && events.value.length > 0) {
      eventId.value = events.value[0].id
    }
  } catch {
    events.value = []
  }
}

async function loadList() {
  if (!eventId.value) {
    rows.value = []
    return
  }
  loading.value = true
  try {
    const data = await fetchCheckins(
      compactParams({ eventId: eventId.value, keyword: keyword.value.trim() })
    )
    rows.value = toList(data)
  } catch {
    rows.value = []
  } finally {
    loading.value = false
  }
}

watch(eventId, () => {
  loadList()
})

async function handleCheckin() {
  if (!eventId.value) {
    ElMessage.warning('请先选择赛事')
    return
  }
  const value = keyword.value.trim()
  if (!value) {
    ElMessage.warning('请输入参赛号或学号')
    return
  }
  try {
    const data = await checkin({ eventId: eventId.value, keyword: value })
    const nameText = data?.realName
      ? `${data.realName}${data?.bibNo ? `（${data.bibNo}）` : ''}`
      : data?.bibNo || value
    ElMessage.success(`签到核销成功：${nameText}`)
    keyword.value = ''
    inputRef.value?.focus?.()
    await loadList()
  } catch {
    // 未报名 / 未审核通过 / 已签到 / 组别不符 等业务提示由请求拦截器展示
  }
}

onMounted(async () => {
  await loadEvents()
  if (eventId.value) {
    await loadList()
  }
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">检录签到</h2>
      <span class="page-sub">已签到 {{ checkedCount }} / 共 {{ rows.length }} 人</span>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-select v-model="eventId" placeholder="选择赛事" style="width: 240px">
          <el-option
            v-for="item in events"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
        <el-input
          ref="inputRef"
          v-model="keyword"
          style="width: 220px"
          placeholder="参赛号 / 学号"
          clearable
          @keyup.enter="handleCheckin"
        />
        <el-button type="primary" :loading="loading" @click="handleCheckin">一键签到核销</el-button>
        <el-button @click="loadList">刷新名单</el-button>
      </div>
      <BaseTable :data="rows" :loading="loading" empty-text="暂无签到名单">
        <el-table-column prop="studentNo" label="学号" width="120" />
        <el-table-column prop="realName" label="姓名" width="110" />
        <el-table-column prop="groupName" label="组别" min-width="130" />
        <el-table-column prop="bibNo" label="参赛号" width="100" />
        <el-table-column label="报名状态" width="110">
          <template #default="{ row }">
            <StatusTag type="registrationStatus" :value="row.registrationStatus ?? row.regStatus" />
          </template>
        </el-table-column>
        <el-table-column label="签到状态" width="110">
          <template #default="{ row }">
            <StatusTag type="checkinStatus" :value="row.checkinStatus ?? row.status" />
          </template>
        </el-table-column>
        <el-table-column label="签到时间" width="150">
          <template #default="{ row }">{{ formatDateTime(row.checkinTime) }}</template>
        </el-table-column>
      </BaseTable>
      <p class="muted" style="margin-top: 10px">
        异常提示：未报名 / 未审核通过 / 已签到 / 组别不符 均由后端校验并返回原因；核销成功后名单自动刷新，输入框清空并聚焦。
      </p>
    </el-card>
  </section>
</template>
