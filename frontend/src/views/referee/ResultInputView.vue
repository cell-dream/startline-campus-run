<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import UnitConvertInput from '@/components/business/UnitConvertInput.vue'
import { fetchEvents } from '@/api/event'
import { saveResult } from '@/api/referee'
import { fetchResults } from '@/api/result'
import { RESULT_STATUS, EVENT_TYPE } from '@/constants/dictionary'
import { toList } from '@/utils/data'
import { formatPace, formatRaceTime } from '@/utils/format'

defineOptions({ name: 'ResultInputView' })

const events = ref([])
const eventId = ref(null)
const loading = ref(false)
const rows = ref([])

const dialogVisible = ref(false)
const saving = ref(false)
const current = ref(null)
const form = reactive({
  gunTime: null,
  chipTime: null,
  status: RESULT_STATUS.FINISHED
})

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

async function loadRows() {
  if (!eventId.value) {
    rows.value = []
    return
  }
  loading.value = true
  try {
    const data = await fetchResults({ eventId: eventId.value })
    rows.value = toList(data)
  } catch {
    rows.value = []
  } finally {
    loading.value = false
  }
}

watch(eventId, () => {
  loadRows()
})

function openDialog(row) {
  current.value = row
  form.gunTime = row.gunTime ?? null
  form.chipTime = row.chipTime ?? null
  form.status = row.status ?? RESULT_STATUS.FINISHED
  dialogVisible.value = true
}

async function submit() {
  if (!current.value) {
    return
  }
  if (form.status === RESULT_STATUS.FINISHED && (form.chipTime === null || form.chipTime === '')) {
    ElMessage.warning('完赛必须填写芯片成绩')
    return
  }
  const registrationId = current.value.registrationId
  if (!registrationId) {
    ElMessage.error('缺少报名记录 ID，无法保存成绩')
    return
  }
  saving.value = true
  try {
    await saveResult({
      registrationId,
      gunTime: form.gunTime,
      chipTime: form.chipTime,
      status: form.status
    })
    ElMessage.success('成绩已保存')
    dialogVisible.value = false
    await loadRows()
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await loadEvents()
  if (eventId.value) {
    await loadRows()
  }
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">路跑成绩录入</h2>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-select v-model="eventId" placeholder="选择赛事" style="width: 260px">
          <el-option v-for="item in events" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-button @click="loadRows">刷新</el-button>
        <span class="muted">成绩时间统一按秒存储，输入支持秒或 m'ss" 自动换算</span>
      </div>
      <BaseTable :data="rows" :loading="loading" empty-text="暂无待录入成绩的报名">
        <el-table-column prop="bibNo" label="参赛号" width="100" />
        <el-table-column prop="realName" label="姓名" width="110" />
        <el-table-column prop="groupName" label="组别" min-width="130" />
        <el-table-column label="枪声成绩" width="110" align="right">
          <template #default="{ row }">{{ formatRaceTime(row.gunTime) }}</template>
        </el-table-column>
        <el-table-column label="芯片成绩" width="110" align="right">
          <template #default="{ row }">{{ formatRaceTime(row.chipTime) }}</template>
        </el-table-column>
        <el-table-column label="配速" width="100" align="right">
          <template #default="{ row }">{{ formatPace(row.paceSeconds) }}</template>
        </el-table-column>
        <el-table-column label="成绩状态" width="100">
          <template #default="{ row }">
            <StatusTag type="resultStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110" align="center">
          <template #default="{ row }">
            <el-button size="small" type="primary" plain @click="openDialog(row)">
              {{ row.chipTime === null || row.chipTime === undefined ? '录入' : '修改' }}
            </el-button>
          </template>
        </el-table-column>
      </BaseTable>
    </el-card>

    <el-dialog v-model="dialogVisible" title="录入路跑成绩" width="480px">
      <el-form label-width="100px">
        <el-form-item label="选手">
          <span>{{ current?.realName }}（{{ current?.bibNo }}）</span>
        </el-form-item>
        <el-form-item label="枪声成绩">
          <UnitConvertInput v-model="form.gunTime" />
        </el-form-item>
        <el-form-item label="芯片成绩">
          <UnitConvertInput v-model="form.chipTime" />
        </el-form-item>
        <el-form-item label="成绩状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="RESULT_STATUS.FINISHED">完赛</el-radio>
            <el-radio :value="RESULT_STATUS.DNF">未完赛</el-radio>
            <el-radio :value="RESULT_STATUS.DNS">弃赛</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>
