<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { createRunRecord, fetchMyRunRecords, fetchRunRoutes, fetchRunTasks } from '@/api/run'
import { pickValue, toList } from '@/utils/data'
import { formatDateTime, formatDuration, formatPace } from '@/utils/format'

defineOptions({ name: 'RunRecordView' })

const tasks = ref([])
const routes = ref([])
const records = ref([])
const loadingTasks = ref(false)
const loadingRecords = ref(false)
const submitting = ref(false)

const form = reactive({
  taskId: null,
  routeId: null,
  startTime: '',
  endTime: '',
  distanceKm: 2,
  checkpointIds: []
})

const selectedRoute = computed(
  () => routes.value.find((item) => Number(item.id) === Number(form.routeId)) || null
)

const routeCheckpoints = computed(() => {
  const route = selectedRoute.value
  if (!route) {
    return []
  }
  const list = route.checkpoints || route.checkpointList || []
  return Array.isArray(list) ? [...list].sort((a, b) => Number(a.seq) - Number(b.seq)) : []
})

function taskList(data) {
  if (Array.isArray(data)) {
    return data
  }
  if (Array.isArray(data?.list)) {
    return data.list
  }
  if (Array.isArray(data?.tasks)) {
    return data.tasks
  }
  return []
}

function routeList(data) {
  if (Array.isArray(data)) {
    return data
  }
  if (Array.isArray(data?.list)) {
    return data.list
  }
  if (Array.isArray(data?.routes)) {
    return data.routes
  }
  return []
}

function completedOf(task) {
  return Number(
    pickValue(task, [
      'completedTimes',
      'completedCount',
      'approvedCount',
      'finishedTimes',
      'finishedCount',
      'validCount'
    ]) ?? 0
  )
}

function requiredOf(task) {
  return Number(pickValue(task, ['requiredTimes', 'requiredCount', 'requireTimes']) ?? 0)
}

function progressOf(task) {
  const required = requiredOf(task)
  if (required <= 0) {
    return 0
  }
  return Math.min(100, Math.round((completedOf(task) / required) * 100))
}

function distanceText(row) {
  if (row.distanceKm !== null && row.distanceKm !== undefined) {
    return `${Number(row.distanceKm).toFixed(2)} km`
  }
  if (row.distanceM !== null && row.distanceM !== undefined) {
    return `${(Number(row.distanceM) / 1000).toFixed(2)} km`
  }
  return '—'
}

function durationText(row) {
  if (row.durationSeconds !== null && row.durationSeconds !== undefined) {
    return formatDuration(row.durationSeconds)
  }
  if (row.startTime && row.endTime) {
    const ms = new Date(row.endTime).getTime() - new Date(row.startTime).getTime()
    if (Number.isFinite(ms) && ms >= 0) {
      return formatDuration(ms / 1000)
    }
  }
  return '—'
}

async function loadTasks() {
  loadingTasks.value = true
  try {
    tasks.value = taskList(await fetchRunTasks({}))
    if (!form.taskId && tasks.value.length > 0) {
      form.taskId = tasks.value[0].id
    }
  } catch {
    tasks.value = []
  } finally {
    loadingTasks.value = false
  }
}

async function loadRoutes() {
  try {
    routes.value = routeList(await fetchRunRoutes({}))
  } catch {
    routes.value = []
  }
}

async function loadRecords() {
  loadingRecords.value = true
  try {
    records.value = toList(await fetchMyRunRecords({ page: 1, size: 20 }))
  } catch {
    records.value = []
  } finally {
    loadingRecords.value = false
  }
}

watch(
  () => form.routeId,
  () => {
    form.checkpointIds = routeCheckpoints.value.map((item) => item.id)
  }
)

async function submit() {
  if (!form.taskId) {
    ElMessage.warning('请选择跑步任务')
    return
  }
  if (!form.routeId) {
    ElMessage.warning('请选择跑步路线')
    return
  }
  if (!form.startTime || !form.endTime) {
    ElMessage.warning('请选择开始时间与结束时间')
    return
  }
  if (new Date(form.endTime).getTime() <= new Date(form.startTime).getTime()) {
    ElMessage.warning('结束时间必须晚于开始时间')
    return
  }
  if (!form.checkpointIds.length) {
    ElMessage.warning('请至少勾选一个打卡点')
    return
  }
  submitting.value = true
  try {
    const data = await createRunRecord({
      taskId: form.taskId,
      routeId: form.routeId,
      startTime: form.startTime,
      endTime: form.endTime,
      distanceM: Math.round(Number(form.distanceKm || 0) * 1000),
      checkpointIds: form.checkpointIds
    })
    if (Number(data?.status) === 3) {
      ElMessage.warning('记录已提交，但检测到异常，等待管理员处理')
    } else {
      ElMessage.success('记录已提交，等待审核')
    }
    form.startTime = ''
    form.endTime = ''
    form.distanceKm = 2
    form.checkpointIds = routeCheckpoints.value.map((item) => item.id)
    await Promise.all([loadTasks(), loadRecords()])
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadTasks(), loadRoutes(), loadRecords()])
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">阳光长跑</h2>
      <span class="page-sub">提交跑步记录，审核通过后计入学期任务进度</span>
    </div>

    <div v-loading="loadingTasks" class="fitness-grid">
      <div v-for="task in tasks" :key="task.id" class="fitness-card">
        <div class="fitness-card__name">{{ task.name || task.term || '跑步任务' }}</div>
        <div class="fitness-card__row">
          <span>已完成 {{ completedOf(task) }} / {{ requiredOf(task) }} 次</span>
          <span>{{ progressOf(task) }}%</span>
        </div>
        <el-progress :percentage="progressOf(task)" :stroke-width="8" :show-text="false" />
        <div class="fitness-card__row">
          <span>有效期</span>
          <span>{{ task.startDate || '—' }} ~ {{ task.endDate || '—' }}</span>
        </div>
      </div>
    </div>
    <el-empty v-if="!loadingTasks && tasks.length === 0" description="暂无可用的跑步任务" />

    <el-card shadow="never">
      <template #header>提交跑步记录</template>
      <el-form label-width="100px">
        <el-row :gutter="16">
          <el-col :xs="24" :md="12">
            <el-form-item label="跑步任务">
              <el-select v-model="form.taskId" placeholder="请选择任务" style="width: 100%">
                <el-option
                  v-for="task in tasks"
                  :key="task.id"
                  :label="task.name || task.term || `任务 #${task.id}`"
                  :value="task.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :md="12">
            <el-form-item label="跑步路线">
              <el-select v-model="form.routeId" placeholder="请选择路线" style="width: 100%">
                <el-option
                  v-for="route in routes"
                  :key="route.id"
                  :label="route.name"
                  :value="route.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :md="12">
            <el-form-item label="开始时间">
              <el-date-picker
                v-model="form.startTime"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                placeholder="选择开始时间"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :md="12">
            <el-form-item label="结束时间">
              <el-date-picker
                v-model="form.endTime"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                placeholder="选择结束时间"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :md="12">
            <el-form-item label="本次里程(km)">
              <el-input-number
                v-model="form.distanceKm"
                :min="0"
                :max="50"
                :precision="2"
                :step="0.5"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :md="12">
            <el-form-item label="打卡点">
              <div v-if="routeCheckpoints.length > 0">
                <el-checkbox-group v-model="form.checkpointIds">
                  <el-checkbox
                    v-for="item in routeCheckpoints"
                    :key="item.id"
                    :value="item.id"
                  >
                    {{ item.seq }}. {{ item.name }}
                  </el-checkbox>
                </el-checkbox-group>
              </div>
              <span v-else class="muted">请先选择包含打卡点的路线</span>
            </el-form-item>
          </el-col>
        </el-row>
        <div class="form-actions">
          <el-button type="primary" :loading="submitting" @click="submit">提交记录</el-button>
        </div>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <template #header>我的跑步记录</template>
      <BaseTable :data="records" :loading="loadingRecords" empty-text="暂无跑步记录">
        <el-table-column label="日期" width="130">
          <template #default="{ row }">
            {{ row.runDate || formatDateTime(row.startTime) }}
          </template>
        </el-table-column>
        <el-table-column label="里程" width="100" align="right">
          <template #default="{ row }">{{ distanceText(row) }}</template>
        </el-table-column>
        <el-table-column label="时长" width="110" align="right">
          <template #default="{ row }">{{ durationText(row) }}</template>
        </el-table-column>
        <el-table-column label="配速" width="100" align="right">
          <template #default="{ row }">
            {{ formatPace(row.avgPaceS ?? row.paceSeconds) }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <StatusTag type="runRecordStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="异常类型" width="110">
          <template #default="{ row }">
            <StatusTag type="anomalyType" :value="row.anomalyType ?? 0" />
          </template>
        </el-table-column>
        <el-table-column label="说明" min-width="160">
          <template #default="{ row }">
            {{ row.rejectReason || row.remark || row.anomalyDetail || '—' }}
          </template>
        </el-table-column>
      </BaseTable>
      <p class="muted" style="margin-top: 10px">
        异常类型参考：配速超阈 / 打卡缺序 / 里程超限 / 时间窗异常；异常记录由管理员判定无效或恢复待审核。
      </p>
    </el-card>
  </section>
</template>
