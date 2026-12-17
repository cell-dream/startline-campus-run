<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import BasePagination from '@/components/base/BasePagination.vue'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { fetchAdminRunTasks, saveRunTask, updateRunTaskStatus } from '@/api/run'
import { useTable } from '@/composables/useTable'
import { compactParams } from '@/utils/data'
import { formatPace, formatTerm } from '@/utils/format'

defineOptions({ name: 'RunTaskConfigView' })

const { loading, list, total, pagination, query, search, reset, load, handlePageChange, handleSizeChange } =
  useTable((params) => fetchAdminRunTasks(compactParams(params)), {
    initialQuery: { keyword: '' }
  })

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()

const form = reactive({
  id: null,
  term: '',
  startDate: '',
  endDate: '',
  requiredTimes: 10,
  minDistanceM: 2000,
  maxDistanceM: 5000,
  paceMinS: 180,
  paceMaxS: 600,
  status: 1
})

const rules = {
  term: [
    { required: true, message: '请输入学期（如 2026-2027-1）', trigger: 'blur' },
    { pattern: /^\d{4}-\d{4}-[12]$/, message: '学期格式：2026-2027-1', trigger: 'blur' }
  ],
  startDate: [{ required: true, message: '请选择有效开始日期', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择有效结束日期', trigger: 'change' }],
  requiredTimes: [{ required: true, message: '请输入要求次数', trigger: 'blur' }]
}

function distanceRange(row) {
  const min = row.minDistanceM ?? row.minDistance
  const max = row.maxDistanceM ?? row.maxDistance
  if (min === null || min === undefined || max === null || max === undefined) {
    return '—'
  }
  return `${min} ~ ${max} 米`
}

function paceRange(row) {
  const min = row.paceMinS ?? row.paceMin
  const max = row.paceMaxS ?? row.paceMax
  if (min === null || min === undefined || max === null || max === undefined) {
    return '—'
  }
  return `${formatPace(min)} ~ ${formatPace(max)}`
}

function resetForm() {
  Object.assign(form, {
    id: null,
    term: '',
    startDate: '',
    endDate: '',
    requiredTimes: 10,
    minDistanceM: 2000,
    maxDistanceM: 5000,
    paceMinS: 180,
    paceMaxS: 600,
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
    term: row.term || '',
    startDate: row.startDate || '',
    endDate: row.endDate || '',
    requiredTimes: Number(row.requiredTimes ?? row.required_times ?? 10),
    minDistanceM: Number(row.minDistanceM ?? 2000),
    maxDistanceM: Number(row.maxDistanceM ?? 5000),
    paceMinS: Number(row.paceMinS ?? 180),
    paceMaxS: Number(row.paceMaxS ?? 600),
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
    await saveRunTask({ ...form })
    ElMessage.success(form.id ? '任务已更新' : '任务已创建')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row) {
  const next = Number(row.status) === 1 ? 0 : 1
  await updateRunTaskStatus({ id: row.id, status: next })
  ElMessage.success(next === 1 ? '任务已启用' : '任务已停用')
  await load()
}
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">跑步任务配置</h2>
      <el-button type="primary" @click="openCreate">新增任务</el-button>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-input
          v-model="query.keyword"
          placeholder="搜索学期 / 关键字"
          clearable
          @keyup.enter="search"
        />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <BaseTable :data="list" :loading="loading" empty-text="暂无跑步任务">
        <el-table-column label="学期" min-width="170">
          <template #default="{ row }">{{ formatTerm(row.term) }}</template>
        </el-table-column>
        <el-table-column label="有效日期" width="200">
          <template #default="{ row }">{{ row.startDate || '—' }} ~ {{ row.endDate || '—' }}</template>
        </el-table-column>
        <el-table-column label="要求次数" width="100" align="right">
          <template #default="{ row }">{{ row.requiredTimes ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="单次里程要求" min-width="140">
          <template #default="{ row }">{{ distanceRange(row) }}</template>
        </el-table-column>
        <el-table-column label="配速阈值" width="160">
          <template #default="{ row }">{{ paceRange(row) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <StatusTag type="taskStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" align="center">
          <template #default="{ row }">
            <el-button size="small" type="primary" plain @click="openEdit(row)">编辑</el-button>
            <ConfirmButton
              :type="Number(row.status) === 1 ? 'danger' : 'success'"
              size="small"
              plain
              :button-text="Number(row.status) === 1 ? '停用' : '启用'"
              :confirm-text="Number(row.status) === 1 ? '确定停用该任务吗？' : '确定启用该任务吗？'"
              :action="() => toggleStatus(row)"
            />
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑任务' : '新增任务'" width="560px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item label="学期" prop="term">
          <el-input v-model="form.term" placeholder="如 2026-2027-1" />
        </el-form-item>
        <el-form-item label="有效开始" prop="startDate">
          <el-date-picker
            v-model="form.startDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="有效结束" prop="endDate">
          <el-date-picker
            v-model="form.endDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="要求次数" prop="requiredTimes">
          <el-input-number v-model="form.requiredTimes" :min="1" :max="200" />
        </el-form-item>
        <el-form-item label="单次里程下限(米)">
          <el-input-number v-model="form.minDistanceM" :min="0" :step="500" />
        </el-form-item>
        <el-form-item label="单次里程上限(米)">
          <el-input-number v-model="form.maxDistanceM" :min="0" :step="500" />
        </el-form-item>
        <el-form-item label="配速下限(秒/km)">
          <el-input-number v-model="form.paceMinS" :min="0" :step="10" />
        </el-form-item>
        <el-form-item label="配速上限(秒/km)">
          <el-input-number v-model="form.paceMaxS" :min="0" :step="10" />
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
