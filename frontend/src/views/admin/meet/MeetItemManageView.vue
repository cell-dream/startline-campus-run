<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { fetchEvents } from '@/api/event'
import { deleteMeetItem, fetchMeetItems, saveMeetItem } from '@/api/meet'
import { toList } from '@/utils/data'

defineOptions({ name: 'MeetItemManageView' })

const events = ref([])
const eventId = ref(null)
const items = ref([])
const loading = ref(false)

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()

const form = reactive({
  id: null,
  name: '',
  type: 0,
  distanceOrSpec: '',
  genderScope: '',
  topN: 2,
  byBestScore: 1
})

const rules = {
  name: [{ required: true, message: '请输入项目名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择项目类型', trigger: 'change' }]
}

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
  loading.value = true
  try {
    items.value = toList(await fetchMeetItems({ eventId: eventId.value }))
  } catch {
    items.value = []
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    id: null,
    name: '',
    type: 0,
    distanceOrSpec: '',
    genderScope: '',
    topN: 2,
    byBestScore: 1
  })
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(row) {
  resetForm()
  Object.assign(form, {
    id: row.id,
    name: row.name || '',
    type: Number(row.type ?? 0),
    distanceOrSpec: row.distanceOrSpec || '',
    genderScope: row.genderScope ?? '',
    topN: Number(row.topN ?? 2),
    byBestScore: Number(row.byBestScore ?? 1)
  })
  dialogVisible.value = true
}

async function submit() {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  saving.value = true
  try {
    await saveMeetItem({ ...form, eventId: Number(eventId.value) })
    ElMessage.success(form.id ? '项目已更新' : '项目已创建')
    dialogVisible.value = false
    await loadItems()
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  await deleteMeetItem(row.id)
  ElMessage.success('项目已删除')
  await loadItems()
}

watch(eventId, loadItems)

onMounted(async () => {
  await loadEvents()
  if (eventId.value) {
    await loadItems()
  }
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">运动会项目管理</h2>
      <div class="page-toolbar">
        <el-select v-model="eventId" placeholder="选择运动会" style="width: 240px">
          <el-option
            v-for="item in eventOptions"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
        <el-button type="primary" @click="openCreate">新增项目</el-button>
      </div>
    </div>
    <el-card shadow="never">
      <BaseTable :data="items" :loading="loading" empty-text="暂无比赛项目">
        <el-table-column prop="name" label="项目名称" min-width="140" />
        <el-table-column label="类型" width="90">
          <template #default="{ row }">
            <StatusTag type="meetItemType" :value="row.type" />
          </template>
        </el-table-column>
        <el-table-column label="距离 / 器材" min-width="130">
          <template #default="{ row }">{{ row.distanceOrSpec || '—' }}</template>
        </el-table-column>
        <el-table-column label="组别范围" width="110">
          <template #default="{ row }">{{ row.genderScope || '—' }}</template>
        </el-table-column>
        <el-table-column label="晋级名额" width="100" align="center">
          <template #default="{ row }">{{ row.topN ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="最好成绩补位" width="130" align="center">
          <template #default="{ row }">{{ Number(row.byBestScore) === 1 ? '是' : '否' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170" align="center">
          <template #default="{ row }">
            <el-button size="small" type="primary" plain @click="openEdit(row)">编辑</el-button>
            <ConfirmButton
              type="danger"
              size="small"
              plain
              button-text="删除"
              confirm-text="确定删除该项目吗？已有赛程时后端将拒绝删除。"
              :action="() => handleDelete(row)"
            />
          </template>
        </el-table-column>
      </BaseTable>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑项目' : '新增项目'" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="项目名称" prop="name">
          <el-input v-model="form.name" placeholder="如：男子 100 米" />
        </el-form-item>
        <el-form-item label="项目类型" prop="type">
          <el-radio-group v-model="form.type">
            <el-radio :value="0">径赛</el-radio>
            <el-radio :value="1">田赛</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="Number(form.type) === 0 ? '距离(米)' : '器材规格'">
          <el-input v-model="form.distanceOrSpec" placeholder="如 100 / 跳高架 / 铅球 5kg" />
        </el-form-item>
        <el-form-item label="组别范围">
          <el-input v-model="form.genderScope" placeholder="如：男子组 / 女子组 / 不限" />
        </el-form-item>
        <el-form-item label="晋级名额">
          <el-input-number v-model="form.topN" :min="1" :max="20" />
        </el-form-item>
        <el-form-item label="最好成绩补位">
          <el-switch v-model="form.byBestScore" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>
