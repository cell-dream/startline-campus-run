<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BasePagination from '@/components/base/BasePagination.vue'
import BaseTable from '@/components/base/BaseTable.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import ImportDialog from '@/components/business/ImportDialog.vue'
import {
  createFitnessRecord,
  fetchFitnessProjects,
  fetchFitnessRecords,
  importFitnessRecords
} from '@/api/fitness'
import { useTable } from '@/composables/useTable'
import { compactParams, toList } from '@/utils/data'

defineOptions({ name: 'FitnessInputView' })

const projects = ref([])
const projectId = ref(null)
const term = ref('2026-2027-1')
const importVisible = ref(false)

const singleFormRef = ref()
const submitting = ref(false)
const singleResult = ref(null)
const singleForm = reactive({ studentId: null, rawValue: null })

const singleRules = {
  studentId: [{ required: true, message: '请输入学生 ID', trigger: 'blur' }],
  rawValue: [{ required: true, message: '请输入原始成绩', trigger: 'blur' }]
}

const { loading, list, total, pagination, query, search, reset, load, handlePageChange, handleSizeChange } =
  useTable(
    (params) =>
      fetchFitnessRecords(
        compactParams({
          ...params,
          projectId: projectId.value,
          term: term.value.trim()
        })
      ),
    { initialQuery: { keyword: '' }, immediate: false }
  )

async function loadProjects() {
  try {
    projects.value = toList(await fetchFitnessProjects({}))
    if (!projectId.value && projects.value.length > 0) {
      projectId.value = projects.value[0].id
    }
  } catch {
    projects.value = []
  }
}

async function submitSingle() {
  if (!singleFormRef.value) {
    return
  }
  const valid = await singleFormRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  if (!projectId.value) {
    ElMessage.warning('请先选择体测项目')
    return
  }
  submitting.value = true
  try {
    const data = await createFitnessRecord({
      userId: singleForm.studentId,
      projectId: projectId.value,
      term: term.value.trim(),
      rawValue: singleForm.rawValue
    })
    singleResult.value = {
      score: data?.score,
      grade: data?.grade,
      pass: data?.pass
    }
    ElMessage.success('体测成绩已录入')
    singleForm.rawValue = null
    await load()
  } finally {
    submitting.value = false
  }
}

async function submitImport(file) {
  if (!projectId.value) {
    ElMessage.warning('请先选择体测项目')
    throw new Error('缺少体测项目')
  }
  const formData = new FormData()
  formData.append('file', file)
  formData.append('projectId', String(projectId.value))
  formData.append('term', term.value.trim())
  const data = await importFitnessRecords(formData)
  await load()
  return data
}

let ready = false

watch([projectId, term], () => {
  if (ready) {
    search()
  }
})

onMounted(async () => {
  await loadProjects()
  ready = true
  await load()
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">体测成绩录入</h2>
      <span class="page-sub">录入与评分解耦：录入仅提交原始值，得分与等级由后端按标准计算</span>
    </div>

    <el-card shadow="never">
      <div class="filter-bar">
        <el-select v-model="projectId" placeholder="选择体测项目" style="width: 200px">
          <el-option
            v-for="item in projects"
            :key="item.id"
            :label="`${item.name}${item.unit ? `（${item.unit}）` : ''}`"
            :value="item.id"
          />
        </el-select>
        <el-input v-model="term" placeholder="学期，如 2026-2027-1" style="width: 180px" />
        <el-button type="primary" @click="search">查询成绩</el-button>
        <el-button type="success" plain @click="importVisible = true">按项目批量导入</el-button>
      </div>

      <el-form
        ref="singleFormRef"
        :model="singleForm"
        :rules="singleRules"
        inline
        label-width="90px"
      >
        <el-form-item label="学生 ID" prop="studentId">
          <el-input-number v-model="singleForm.studentId" :min="1" :controls="false" />
        </el-form-item>
        <el-form-item label="原始成绩" prop="rawValue">
          <el-input-number v-model="singleForm.rawValue" :precision="2" :step="1" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="submitSingle">录入单条成绩</el-button>
        </el-form-item>
      </el-form>
      <el-alert
        v-if="singleResult"
        type="success"
        :closable="false"
        show-icon
        :title="`录入成功：得分 ${singleResult.score ?? '—'}，等级 ${singleResult.grade || '—'}，${singleResult.pass ? '合格' : '需补测'}`"
      />
      <p class="muted">
        提示：学生 ID 对应学生账号的 userId（管理员可在「学生管理」中查看）；批量导入按当前所选项目与学期写入。
      </p>
    </el-card>

    <el-card shadow="never">
      <template #header>成绩列表</template>
      <div class="filter-bar">
        <el-input
          v-model="query.keyword"
          placeholder="学号 / 姓名"
          clearable
          @keyup.enter="search"
        />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <BaseTable :data="list" :loading="loading" empty-text="暂无体测成绩">
        <el-table-column prop="studentNo" label="学号" width="120" />
        <el-table-column prop="realName" label="姓名" width="100" />
        <el-table-column label="项目" min-width="120">
          <template #default="{ row }">{{ row.projectName || row.itemName || '—' }}</template>
        </el-table-column>
        <el-table-column label="原始值" width="110" align="right">
          <template #default="{ row }">
            {{ row.rawValue ?? row.value ?? '—' }}{{ row.unit || '' }}
          </template>
        </el-table-column>
        <el-table-column prop="score" label="得分" width="80" align="right" />
        <el-table-column prop="grade" label="等级" width="90" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <StatusTag type="fitnessRecordStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column prop="batchNo" label="批次" width="130" />
        <el-table-column prop="testDate" label="测试日期" width="110" />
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

    <ImportDialog
      v-model="importVisible"
      title="批量导入体测成绩"
      tip="按当前项目与学期导入 .xlsx（≤ 5MB），每 500 行一个事务，逐行返回成功 / 失败原因"
      :submit-import="submitImport"
    />
  </section>
</template>
