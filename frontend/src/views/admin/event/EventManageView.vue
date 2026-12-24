<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import BasePagination from '@/components/base/BasePagination.vue'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { fetchEvents, saveEvent, updateEventStatus } from '@/api/event'
import { useTable } from '@/composables/useTable'
import { statusOptions } from '@/constants/statusMeta'
import { compactParams } from '@/utils/data'
import { formatDateTime } from '@/utils/format'

defineOptions({ name: 'EventManageView' })

const router = useRouter()
const typeOptions = statusOptions('eventType')
const statusOptionsList = statusOptions('eventStatus')

const { loading, list, total, pagination, query, search, reset, load, handlePageChange, handleSizeChange } =
  useTable((params) => fetchEvents(compactParams(params)), {
    initialQuery: { keyword: '', type: '', status: '' }
  })

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()

const form = reactive({
  id: null,
  name: '',
  type: 1,
  location: '',
  eventDate: '',
  signStart: '',
  signEnd: '',
  description: '',
  cover: ''
})

const rules = {
  name: [{ required: true, message: '请输入赛事名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择赛事类型', trigger: 'change' }],
  location: [{ required: true, message: '请输入比赛地点', trigger: 'blur' }],
  eventDate: [{ required: true, message: '请选择比赛日期', trigger: 'change' }],
  signStart: [{ required: true, message: '请选择报名开始时间', trigger: 'change' }],
  signEnd: [{ required: true, message: '请选择报名截止时间', trigger: 'change' }]
}

function resetForm() {
  Object.assign(form, {
    id: null,
    name: '',
    type: 1,
    location: '',
    eventDate: '',
    signStart: '',
    signEnd: '',
    description: '',
    cover: ''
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
    type: row.type ?? 1,
    location: row.location || '',
    eventDate: row.eventDate || '',
    signStart: row.signStart || '',
    signEnd: row.signEnd || '',
    description: row.description || '',
    cover: row.cover || ''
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
    await saveEvent({ ...form, name: form.name.trim() })
    ElMessage.success(form.id ? '赛事已更新' : '赛事已创建')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function changeStatus(row, status) {
  await updateEventStatus({ id: row.id, status })
  const textMap = { 1: '赛事已发布', 2: '赛事已结束', 3: '赛事已下架' }
  ElMessage.success(textMap[status] || '状态已更新')
  await load()
}

function goGroups(row) {
  router.push(`/admin/events/${row.id}/groups`)
}
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">赛事管理</h2>
      <el-button type="primary" class="btn-orange" @click="openCreate">新建赛事</el-button>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-input
          v-model="query.keyword"
          placeholder="搜索赛事名称"
          clearable
          @keyup.enter="search"
        />
        <el-select v-model="query.type" placeholder="赛事类型" clearable>
          <el-option
            v-for="item in typeOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select v-model="query.status" placeholder="赛事状态" clearable>
          <el-option
            v-for="item in statusOptionsList"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <BaseTable :data="list" :loading="loading" empty-text="暂无赛事">
        <el-table-column prop="name" label="赛事名称" min-width="170" />
        <el-table-column label="类型" width="90">
          <template #default="{ row }">
            <StatusTag type="eventType" :value="row.type" />
          </template>
        </el-table-column>
        <el-table-column prop="location" label="地点" min-width="140" />
        <el-table-column prop="eventDate" label="比赛日期" width="110" />
        <el-table-column label="报名截止" width="150">
          <template #default="{ row }">{{ formatDateTime(row.signEnd) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <StatusTag type="eventStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="320" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" plain @click="openEdit(row)">编辑</el-button>
            <el-button size="small" plain @click="goGroups(row)">组别</el-button>
            <template v-if="row.status === 1">
              <ConfirmButton
                type="warning"
                size="small"
                plain
                button-text="结束"
                confirm-text="确定结束该赛事吗？结束后不再接受报名。"
                :action="() => changeStatus(row, 2)"
              />
              <ConfirmButton
                type="danger"
                size="small"
                plain
                button-text="下架"
                confirm-text="确定下架该赛事吗？"
                :action="() => changeStatus(row, 3)"
              />
            </template>
            <el-button
              v-else
              size="small"
              type="success"
              plain
              @click="changeStatus(row, 1)"
            >
              发布
            </el-button>
          </template>
        </el-table-column>
      </BaseTable>
      <div class="pager-wrap">
        <BasePagination
          :page="pagination.page"
          :size="pagination.size"
          :total="total"
          @update:page="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑赛事' : '新建赛事'" width="560px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="赛事名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入赛事名称" />
        </el-form-item>
        <el-form-item label="赛事类型" prop="type">
          <el-radio-group v-model="form.type">
            <el-radio :value="1">路跑</el-radio>
            <el-radio :value="2">运动会</el-radio>
            <el-radio :value="3">阳光长跑</el-radio>
            <el-radio :value="4">体测</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="比赛地点" prop="location">
          <el-input v-model="form.location" placeholder="请输入比赛地点" />
        </el-form-item>
        <el-form-item label="比赛日期" prop="eventDate">
          <el-date-picker
            v-model="form.eventDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择比赛日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="报名开始" prop="signStart">
          <el-date-picker
            v-model="form.signStart"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="选择报名开始时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="报名截止" prop="signEnd">
          <el-date-picker
            v-model="form.signEnd"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="选择报名截止时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="赛事说明">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="请输入赛事说明" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>
