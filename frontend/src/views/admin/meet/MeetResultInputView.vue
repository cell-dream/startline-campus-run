<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import UnitConvertInput from '@/components/business/UnitConvertInput.vue'
import { fetchEvents } from '@/api/event'
import { fetchMeetItems, fetchSchedule, saveMeetResult } from '@/api/meet'
import { RESULT_STATUS } from '@/constants/dictionary'
import { toList } from '@/utils/data'
import { formatDateTime } from '@/utils/format'

defineOptions({ name: 'MeetResultInputView' })

const events = ref([])
const eventId = ref(null)
const items = ref([])
const itemId = ref('')
const rows = ref([])
const loading = ref(false)

const dialogVisible = ref(false)
const saving = ref(false)
const current = ref(null)
const resultInfo = ref(null)

const form = reactive({
  rawScore: null,
  unit: 'auto',
  status: RESULT_STATUS.FINISHED
})

const eventOptions = computed(() => {
  const meetEvents = events.value.filter((item) => Number(item.type) === 1)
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

async function loadRows() {
  if (!eventId.value) {
    rows.value = []
    return
  }
  loading.value = true
  try {
    const params = { eventId: eventId.value }
    if (itemId.value) {
      params.itemId = itemId.value
    }
    rows.value = toList(await fetchSchedule(params))
  } catch {
    rows.value = []
  } finally {
    loading.value = false
  }
}

function openDialog(row) {
  current.value = row
  form.rawScore = row.rawScore ?? row.score ?? null
  form.unit = 'auto'
  form.status = RESULT_STATUS.FINISHED
  resultInfo.value = null
  dialogVisible.value = true
}

async function submit() {
  if (!current.value) {
    return
  }
  if (form.rawScore === null || form.rawScore === undefined || form.rawScore === '') {
    ElMessage.warning('请填写原始成绩')
    return
  }
  saving.value = true
  try {
    const data = await saveMeetResult({
      arrangementId: current.value.id,
      rawScore: form.rawScore,
      unit: form.unit,
      status: form.status
    })
    resultInfo.value = {
      converted: data?.converted,
      rank: data?.rank,
      recordBroken: data?.recordBroken
    }
    ElMessage.success('成绩已录入')
    await loadRows()
  } finally {
    saving.value = false
  }
}

watch(eventId, async () => {
  itemId.value = ''
  await loadItems()
  await loadRows()
})

watch(itemId, loadRows)

onMounted(async () => {
  await loadEvents()
  if (eventId.value) {
    await loadItems()
    await loadRows()
  }
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">运动会成绩录入</h2>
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
        <el-select v-model="itemId" placeholder="全部项目" clearable style="width: 180px">
          <el-option v-for="item in items" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-button @click="loadRows">刷新</el-button>
        <span class="muted">径赛统一按秒提交（支持 m'ss" 换算），田赛按米 / 器材原始值</span>
      </div>
      <BaseTable :data="rows" :loading="loading" empty-text="暂无赛程与参赛安排">
        <el-table-column prop="itemName" label="项目" min-width="130" />
        <el-table-column label="轮次" width="80">
          <template #default="{ row }">{{ Number(row.round) === 1 ? '决赛' : '预赛' }}</template>
        </el-table-column>
        <el-table-column prop="heat" label="组次" width="70" align="center" />
        <el-table-column prop="lane" label="道次" width="70" align="center" />
        <el-table-column prop="realName" label="运动员" width="100" />
        <el-table-column prop="place" label="场地" width="110" />
        <el-table-column label="比赛时间" width="150">
          <template #default="{ row }">{{ formatDateTime(row.startTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <StatusTag type="resultStatus" :value="row.resultStatus ?? row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center">
          <template #default="{ row }">
            <el-button size="small" type="primary" plain @click="openDialog(row)">录入</el-button>
          </template>
        </el-table-column>
      </BaseTable>
    </el-card>

    <el-dialog v-model="dialogVisible" title="录入运动会成绩" width="500px">
      <el-form label-width="100px">
        <el-form-item label="选手 / 项目">
          <span>{{ current?.realName || '—' }} · {{ current?.itemName || '—' }}</span>
        </el-form-item>
        <el-form-item label="原始成绩">
          <UnitConvertInput
            v-model="form.rawScore"
            placeholder="径赛输入秒或 m'ss&quot;；田赛输入原始数值"
          />
        </el-form-item>
        <el-form-item label="成绩单位">
          <el-radio-group v-model="form.unit">
            <el-radio value="auto">自动</el-radio>
            <el-radio value="s">秒</el-radio>
            <el-radio value="cm">厘米</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="成绩状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="RESULT_STATUS.FINISHED">完赛</el-radio>
            <el-radio :value="RESULT_STATUS.DNF">未完赛</el-radio>
            <el-radio :value="RESULT_STATUS.DNS">弃赛</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-alert
          v-if="resultInfo"
          type="success"
          :closable="false"
          show-icon
          :title="`换算结果：${resultInfo.converted ?? '—'}，名次：${resultInfo.rank ?? '—'}，破纪录：${resultInfo.recordBroken ? '是' : '否'}`"
        />
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">关闭</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存成绩</el-button>
      </template>
    </el-dialog>
  </section>
</template>
