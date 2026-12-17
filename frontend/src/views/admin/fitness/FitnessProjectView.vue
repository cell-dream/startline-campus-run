<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import {
  fetchFitnessProjects,
  fetchFitnessStandards,
  recalculateFitnessRecords,
  saveFitnessProject,
  saveFitnessStandard
} from '@/api/fitness'
import { toList } from '@/utils/data'

defineOptions({ name: 'FitnessProjectView' })

const projects = ref([])
const standards = ref([])
const selectedProjectId = ref(null)
const loading = ref(false)
const standardLoading = ref(false)

const projectVisible = ref(false)
const projectSaving = ref(false)
const projectFormRef = ref()
const projectForm = reactive({ id: null, name: '', unit: '秒', weight: 1 })

const standardVisible = ref(false)
const standardSaving = ref(false)
const standardFormRef = ref()
const standardForm = reactive({
  id: null,
  gender: 1,
  thresholdMin: 0,
  thresholdMax: 0,
  score: 60
})

const projectRules = {
  name: [{ required: true, message: '请输入项目名称', trigger: 'blur' }],
  unit: [{ required: true, message: '请选择单位', trigger: 'change' }]
}

const standardRules = {
  gender: [{ required: true, message: '请选择性别', trigger: 'change' }],
  score: [{ required: true, message: '请输入得分', trigger: 'blur' }]
}

const selectedProject = computed(
  () => projects.value.find((item) => Number(item.id) === Number(selectedProjectId.value)) || null
)

async function loadProjects() {
  loading.value = true
  try {
    projects.value = toList(await fetchFitnessProjects({}))
    if (!selectedProjectId.value && projects.value.length > 0) {
      selectedProjectId.value = projects.value[0].id
    }
  } catch {
    projects.value = []
  } finally {
    loading.value = false
  }
}

async function loadStandards() {
  if (!selectedProjectId.value) {
    standards.value = []
    return
  }
  standardLoading.value = true
  try {
    standards.value = toList(await fetchFitnessStandards({ projectId: selectedProjectId.value }))
  } catch {
    standards.value = []
  } finally {
    standardLoading.value = false
  }
}

function openProjectCreate() {
  Object.assign(projectForm, { id: null, name: '', unit: '秒', weight: 1 })
  projectVisible.value = true
}

function openProjectEdit(row) {
  Object.assign(projectForm, {
    id: row.id,
    name: row.name || '',
    unit: row.unit || '秒',
    weight: Number(row.weight ?? 1)
  })
  projectVisible.value = true
}

async function submitProject() {
  if (!projectFormRef.value) {
    return
  }
  const valid = await projectFormRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  projectSaving.value = true
  try {
    await saveFitnessProject({ ...projectForm })
    ElMessage.success(projectForm.id ? '项目已更新' : '项目已创建')
    projectVisible.value = false
    await loadProjects()
  } finally {
    projectSaving.value = false
  }
}

function openStandardCreate() {
  if (!selectedProjectId.value) {
    ElMessage.warning('请先选择体测项目')
    return
  }
  Object.assign(standardForm, {
    id: null,
    gender: 1,
    thresholdMin: 0,
    thresholdMax: 0,
    score: 60
  })
  standardVisible.value = true
}

function openStandardEdit(row) {
  Object.assign(standardForm, {
    id: row.id,
    gender: Number(row.gender ?? 1),
    thresholdMin: Number(row.thresholdMin ?? 0),
    thresholdMax: Number(row.thresholdMax ?? 0),
    score: Number(row.score ?? 0)
  })
  standardVisible.value = true
}

async function submitStandard() {
  if (!standardFormRef.value) {
    return
  }
  const valid = await standardFormRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  standardSaving.value = true
  try {
    await saveFitnessStandard({
      ...standardForm,
      projectId: Number(selectedProjectId.value)
    })
    ElMessage.success(standardForm.id ? '评分标准已更新' : '评分标准已创建')
    standardVisible.value = false
    await loadStandards()
  } finally {
    standardSaving.value = false
  }
}

async function handleRecalculate() {
  if (!selectedProjectId.value) {
    ElMessage.warning('请先选择体测项目')
    return
  }
  await recalculateFitnessRecords({ projectId: selectedProjectId.value })
  ElMessage.success('已按评分标准触发全量重算')
  await loadStandards()
}

watch(selectedProjectId, loadStandards)

onMounted(async () => {
  await loadProjects()
  if (selectedProjectId.value) {
    await loadStandards()
  }
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">体测项目管理</h2>
      <span class="page-sub">项目与评分标准分离配置，标准调整后可触发全量重算</span>
    </div>
    <el-row :gutter="16">
      <el-col :xs="24" :lg="10">
        <el-card shadow="never">
          <template #header>
            <div class="page-toolbar" style="justify-content: space-between">
              <span>体测项目</span>
              <el-button type="primary" size="small" @click="openProjectCreate">新增项目</el-button>
            </div>
          </template>
          <BaseTable :data="projects" :loading="loading" empty-text="暂无体测项目">
            <el-table-column prop="name" label="项目名称" min-width="110" />
            <el-table-column prop="unit" label="单位" width="70" />
            <el-table-column prop="weight" label="权重" width="70" />
            <el-table-column label="操作" width="160" align="center">
              <template #default="{ row }">
                <el-button
                  size="small"
                  :type="Number(selectedProjectId) === Number(row.id) ? 'primary' : 'default'"
                  @click="selectedProjectId = row.id"
                >
                  标准
                </el-button>
                <el-button size="small" type="primary" plain @click="openProjectEdit(row)">
                  编辑
                </el-button>
              </template>
            </el-table-column>
          </BaseTable>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="14">
        <el-card shadow="never">
          <template #header>
            <div class="page-toolbar" style="justify-content: space-between">
              <span>评分标准{{ selectedProject ? `（${selectedProject.name}）` : '' }}</span>
              <div class="page-toolbar">
                <ConfirmButton
                  type="warning"
                  size="small"
                  plain
                  button-text="重算成绩"
                  confirm-text="将按当前评分标准对全部有效成绩执行重算，确定继续吗？"
                  :action="handleRecalculate"
                />
                <el-button type="primary" size="small" @click="openStandardCreate">新增标准</el-button>
              </div>
            </div>
          </template>
          <BaseTable :data="standards" :loading="standardLoading" empty-text="暂无评分标准">
            <el-table-column label="性别" width="80">
              <template #default="{ row }">{{ Number(row.gender) === 2 ? '女' : '男' }}</template>
            </el-table-column>
            <el-table-column prop="thresholdMin" label="阈值下限" width="110" />
            <el-table-column prop="thresholdMax" label="阈值上限" width="110" />
            <el-table-column prop="score" label="得分" width="90" />
            <el-table-column label="操作" width="90" align="center">
              <template #default="{ row }">
                <el-button size="small" type="primary" plain @click="openStandardEdit(row)">
                  编辑
                </el-button>
              </template>
            </el-table-column>
          </BaseTable>
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="projectVisible" :title="projectForm.id ? '编辑项目' : '新增项目'" width="460px">
      <el-form ref="projectFormRef" :model="projectForm" :rules="projectRules" label-width="90px">
        <el-form-item label="项目名称" prop="name">
          <el-input v-model="projectForm.name" placeholder="如：1000 米" />
        </el-form-item>
        <el-form-item label="单位" prop="unit">
          <el-select v-model="projectForm.unit" style="width: 160px">
            <el-option label="秒" value="秒" />
            <el-option label="厘米" value="厘米" />
            <el-option label="个" value="个" />
            <el-option label="次" value="次" />
          </el-select>
        </el-form-item>
        <el-form-item label="权重">
          <el-input-number v-model="projectForm.weight" :min="0" :precision="2" :step="0.1" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="projectVisible = false">取消</el-button>
        <el-button type="primary" :loading="projectSaving" @click="submitProject">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="standardVisible"
      :title="standardForm.id ? '编辑评分标准' : '新增评分标准'"
      width="460px"
    >
      <el-form
        ref="standardFormRef"
        :model="standardForm"
        :rules="standardRules"
        label-width="90px"
      >
        <el-form-item label="性别" prop="gender">
          <el-radio-group v-model="standardForm.gender">
            <el-radio :value="1">男</el-radio>
            <el-radio :value="2">女</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="阈值下限">
          <el-input-number v-model="standardForm.thresholdMin" :step="1" />
        </el-form-item>
        <el-form-item label="阈值上限">
          <el-input-number v-model="standardForm.thresholdMax" :step="1" />
        </el-form-item>
        <el-form-item label="得分" prop="score">
          <el-input-number v-model="standardForm.score" :min="0" :max="100" :precision="1" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="standardVisible = false">取消</el-button>
        <el-button type="primary" :loading="standardSaving" @click="submitStandard">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>
