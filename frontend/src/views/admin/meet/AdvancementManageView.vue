<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import ImportDialog from '@/components/business/ImportDialog.vue'
import { fetchEvents } from '@/api/event'
import {
  fetchAdvancements,
  fetchMeetItems,
  generateAdvancements,
  importAdvancements
} from '@/api/meet'
import { toList } from '@/utils/data'

defineOptions({ name: 'AdvancementManageView' })

const events = ref([])
const eventId = ref(null)
const items = ref([])
const itemId = ref('')
const topN = ref(2)
const list = ref([])
const loading = ref(false)
const generating = ref(false)
const importVisible = ref(false)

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
    itemId.value = ''
    return
  }
  try {
    items.value = toList(await fetchMeetItems({ eventId: eventId.value }))
    if (items.value.length > 0 && !itemId.value) {
      itemId.value = items.value[0].id
    }
  } catch {
    items.value = []
  }
}

async function loadAdvancements() {
  if (!eventId.value || !itemId.value) {
    list.value = []
    return
  }
  loading.value = true
  try {
    const data = await fetchAdvancements({ eventId: eventId.value, itemId: itemId.value })
    list.value = toList(data)
  } catch {
    list.value = []
  } finally {
    loading.value = false
  }
}

async function handleGenerate() {
  if (!eventId.value || !itemId.value) {
    ElMessage.warning('请先选择运动会与比赛项目')
    return
  }
  generating.value = true
  try {
    await generateAdvancements({
      eventId: eventId.value,
      itemId: itemId.value,
      topN: topN.value,
      byBestScore: true
    })
    ElMessage.success('晋级名单已按规则生成')
    await loadAdvancements()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    generating.value = false
  }
}

async function submitImport(file) {
  if (!eventId.value || !itemId.value) {
    ElMessage.warning('请先选择运动会与比赛项目')
    throw new Error('缺少赛事或项目')
  }
  const formData = new FormData()
  formData.append('file', file)
  formData.append('eventId', String(eventId.value))
  formData.append('itemId', String(itemId.value))
  const data = await importAdvancements(formData)
  await loadAdvancements()
  return data
}

function sourceText(row) {
  return Number(row.source) === 1 ? 'Excel 导入' : '规则生成'
}

watch(eventId, async () => {
  itemId.value = ''
  await loadItems()
  await loadAdvancements()
})

watch(itemId, loadAdvancements)

onMounted(async () => {
  await loadEvents()
  if (eventId.value) {
    await loadItems()
    await loadAdvancements()
  }
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">晋级名单管理</h2>
      <div class="page-toolbar">
        <el-button type="primary" :loading="generating" @click="handleGenerate">
          按规则生成
        </el-button>
        <el-button type="success" plain @click="importVisible = true">Excel 导入</el-button>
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
        <el-select v-model="itemId" placeholder="选择比赛项目" style="width: 200px">
          <el-option v-for="item in items" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <span class="muted">每组前 N 名 + 最好成绩补足：</span>
        <el-input-number v-model="topN" :min="1" :max="20" style="width: 110px" />
        <ConfirmButton
          type="primary"
          plain
          :button-text="`生成（前 ${topN} 名 + 最好成绩）`"
          confirm-text="按规则生成将覆盖当前项目的晋级名单，确定继续吗？"
          :action="handleGenerate"
        />
      </div>
      <BaseTable :data="list" :loading="loading" empty-text="暂无晋级名单">
        <el-table-column prop="realName" label="姓名" width="110" />
        <el-table-column prop="studentNo" label="学号" width="120" />
        <el-table-column prop="fromHeat" label="来源组次" width="100" align="center" />
        <el-table-column prop="rank" label="预赛名次" width="100" align="center" />
        <el-table-column prop="score" label="成绩" width="120" />
        <el-table-column label="来源" width="120">
          <template #default="{ row }">{{ sourceText(row) }}</template>
        </el-table-column>
      </BaseTable>
    </el-card>

    <ImportDialog
      v-model="importVisible"
      title="导入晋级名单"
      tip="导入将覆盖当前项目已有的晋级名单并留痕，仅支持 .xlsx ≤ 5MB"
      :submit-import="submitImport"
    />
  </section>
</template>
