<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { deleteGroup, fetchEventDetail, fetchGroups, saveGroup } from '@/api/event'
import { statusOptions } from '@/constants/statusMeta'
import { toList } from '@/utils/data'

defineOptions({ name: 'GroupManageView' })

const route = useRoute()
const router = useRouter()
const eventId = route.params.id

const eventInfo = ref(null)
const groups = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()
const genderOptions = statusOptions('genderLimit')

const form = reactive({
  id: null,
  name: '',
  distanceKm: 0,
  quota: 50,
  fee: 0,
  genderLimit: 0,
  status: 1
})

const rules = {
  name: [{ required: true, message: '请输入组别名称', trigger: 'blur' }],
  quota: [{ required: true, message: '请输入名额', trigger: 'blur' }]
}

async function loadEvent() {
  try {
    const data = await fetchEventDetail(eventId)
    eventInfo.value = data?.event || data || {}
  } catch {
    eventInfo.value = null
  }
}

async function loadGroups() {
  loading.value = true
  try {
    const data = await fetchGroups(eventId)
    groups.value = toList(data)
  } catch {
    groups.value = []
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    id: null,
    name: '',
    distanceKm: 0,
    quota: 50,
    fee: 0,
    genderLimit: 0,
    status: 1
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
    distanceKm: Number(row.distanceKm ?? 0),
    quota: Number(row.quota ?? 0),
    fee: Number(row.fee ?? 0),
    genderLimit: Number(row.genderLimit ?? 0),
    status: Number(row.status ?? 1)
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
    await saveGroup({ ...form, eventId: Number(eventId) })
    ElMessage.success(form.id ? '组别已更新' : '组别已创建')
    dialogVisible.value = false
    await loadGroups()
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  await deleteGroup(row.id)
  ElMessage.success('组别已删除')
  await loadGroups()
}

onMounted(async () => {
  await Promise.all([loadEvent(), loadGroups()])
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <div>
        <h2 class="page-title">组别管理</h2>
        <p class="page-sub">
          {{ eventInfo ? `赛事：${eventInfo.name}` : `赛事 #${eventId}` }}
        </p>
      </div>
      <div class="page-toolbar">
        <el-button @click="router.push('/admin/events')">返回赛事管理</el-button>
        <el-button type="primary" @click="openCreate">新增组别</el-button>
      </div>
    </div>
    <el-card shadow="never">
      <BaseTable :data="groups" :loading="loading" empty-text="暂无组别">
        <el-table-column prop="name" label="组别名称" min-width="140" />
        <el-table-column label="距离(km)" width="100" align="right">
          <template #default="{ row }">{{ Number(row.distanceKm ?? 0).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column prop="quota" label="名额" width="80" align="right" />
        <el-table-column prop="signedCount" label="已报" width="80" align="right" />
        <el-table-column label="费用(元)" width="100" align="right">
          <template #default="{ row }">{{ Number(row.fee ?? 0).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column label="性别限制" width="100">
          <template #default="{ row }">
            <StatusTag type="genderLimit" :value="row.genderLimit" />
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <StatusTag type="groupStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" align="center">
          <template #default="{ row }">
            <el-button size="small" type="primary" plain @click="openEdit(row)">编辑</el-button>
            <ConfirmButton
              type="danger"
              size="small"
              plain
              button-text="删除"
              confirm-text="确定删除该组别吗？已有报名时后端将拒绝删除。"
              :action="() => handleDelete(row)"
            />
          </template>
        </el-table-column>
      </BaseTable>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑组别' : '新增组别'" width="500px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="组别名称" prop="name">
          <el-input v-model="form.name" placeholder="如：男子 10 公里" />
        </el-form-item>
        <el-form-item label="距离(km)">
          <el-input-number v-model="form.distanceKm" :min="0" :precision="2" :step="0.5" />
        </el-form-item>
        <el-form-item label="名额" prop="quota">
          <el-input-number v-model="form.quota" :min="0" :step="10" />
        </el-form-item>
        <el-form-item label="费用(元)">
          <el-input-number v-model="form.fee" :min="0" :precision="2" :step="5" />
        </el-form-item>
        <el-form-item label="性别限制">
          <el-select v-model="form.genderLimit" style="width: 160px">
            <el-option
              v-for="item in genderOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="启用状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>
