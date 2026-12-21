<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import ScheduleEditor from '@/components/business/ScheduleEditor.vue'
import { fetchEvents } from '@/api/event'
import {
  fetchMeetItems,
  fetchOrderbook,
  fetchSchedule,
  generateSchedule,
  saveSchedule
} from '@/api/meet'
import { toList } from '@/utils/data'
import { formatDateTime } from '@/utils/format'
import { printPage } from '@/utils/print'

defineOptions({ name: 'ScheduleEditView' })

const events = ref([])
const eventId = ref(null)
const items = ref([])
const rows = ref([])
const loading = ref(false)
const generating = ref(false)
const saving = ref(false)
const conflictMsg = ref('')

const orderbookVisible = ref(false)
const orderbookLoading = ref(false)
const orderbookRows = ref([])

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

function itemNameOf(itemId) {
  const matched = items.value.find((item) => Number(item.id) === Number(itemId))
  return matched ? matched.name : ''
}

function enrichRows(list) {
  return list.map((row) => ({
    ...row,
    itemName: row.itemName || itemNameOf(row.itemId) || '—'
  }))
}

async function loadSchedule() {
  if (!eventId.value) {
    rows.value = []
    return
  }
  loading.value = true
  try {
    const data = await fetchSchedule({ eventId: eventId.value })
    rows.value = enrichRows(toList(data))
  } catch {
    rows.value = []
  } finally {
    loading.value = false
  }
}

async function handleGenerate() {
  if (!eventId.value) {
    ElMessage.warning('请先选择运动会')
    return
  }
  generating.value = true
  conflictMsg.value = ''
  try {
    const data = await generateSchedule({ eventId: eventId.value })
    const schedules = Array.isArray(data?.schedules) ? data.schedules : []
    if (schedules.length > 0) {
      rows.value = enrichRows(schedules)
    } else {
      await loadSchedule()
    }
    ElMessage.success('自动编排完成，可继续手工调整')
  } catch {
    // 编排失败原因由请求拦截器展示
  } finally {
    generating.value = false
  }
}

async function handleSave() {
  if (!eventId.value) {
    return
  }
  saving.value = true
  conflictMsg.value = ''
  try {
    const schedules = rows.value.map((row) => ({
      id: row.id,
      itemId: row.itemId,
      round: row.round,
      heat: row.heat,
      lane: row.lane,
      place: row.place,
      startTime: row.startTime,
      userId: row.userId
    }))
    await saveSchedule({ eventId: eventId.value, schedules })
    ElMessage.success('赛程调整已保存')
    await loadSchedule()
  } catch (error) {
    conflictMsg.value = error?.message || '保存失败：存在赛程冲突，请检查场地、时间与人员安排'
  } finally {
    saving.value = false
  }
}

async function openOrderbook() {
  if (!eventId.value) {
    ElMessage.warning('请先选择运动会')
    return
  }
  orderbookVisible.value = true
  orderbookLoading.value = true
  try {
    const data = await fetchOrderbook({ eventId: eventId.value })
    if (Array.isArray(data?.schedules)) {
      orderbookRows.value = data.schedules
    } else if (Array.isArray(data?.list)) {
      orderbookRows.value = data.list
    } else if (Array.isArray(data)) {
      orderbookRows.value = data
    } else {
      orderbookRows.value = []
    }
  } catch {
    orderbookRows.value = []
  } finally {
    orderbookLoading.value = false
  }
}

async function handlePrint() {
  await printPage()
}

watch(eventId, async () => {
  await loadItems()
  await loadSchedule()
})

onMounted(async () => {
  await loadEvents()
  if (eventId.value) {
    await loadItems()
    await loadSchedule()
  }
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">赛程编排</h2>
      <div class="page-toolbar">
        <el-select v-model="eventId" placeholder="选择运动会" style="width: 220px">
          <el-option
            v-for="item in eventOptions"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
        <el-button type="primary" :loading="generating" @click="handleGenerate">自动编排</el-button>
        <el-button type="success" :loading="saving" @click="handleSave">保存调整</el-button>
        <el-button @click="openOrderbook">秩序册预览</el-button>
      </div>
    </div>
    <el-alert
      v-if="conflictMsg"
      type="error"
      show-icon
      :closable="false"
      :title="`保存失败：${conflictMsg}`"
    />
    <el-card v-loading="loading" shadow="never">
      <template #header>赛程表（可手工调整组次、道次、场地与时间）</template>
      <ScheduleEditor v-model="rows" />
      <p class="muted" style="margin-top: 10px">
        提示：先「自动编排」生成赛程，再手工调整后「保存调整」；保存时后端会重新执行场地、时间与人员冲突校验，冲突项会显示在上方错误提示中。
      </p>
    </el-card>

    <el-dialog v-model="orderbookVisible" title="秩序册预览" width="880px">
      <div v-loading="orderbookLoading">
        <BaseTable :data="orderbookRows" empty-text="暂无秩序册数据">
          <el-table-column label="时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.startTime) }}</template>
          </el-table-column>
          <el-table-column prop="itemName" label="项目" min-width="130" />
          <el-table-column label="轮次" width="80">
            <template #default="{ row }">{{ Number(row.round) === 1 ? '决赛' : '预赛' }}</template>
          </el-table-column>
          <el-table-column prop="heat" label="组次" width="70" align="center" />
          <el-table-column prop="lane" label="道次" width="70" align="center" />
          <el-table-column prop="place" label="场地" width="120" />
          <el-table-column prop="realName" label="运动员" width="100" />
        </BaseTable>
      </div>
      <template #footer>
        <el-button @click="orderbookVisible = false">关闭</el-button>
        <el-button type="primary" @click="handlePrint">打印</el-button>
      </template>
    </el-dialog>
  </section>
</template>
