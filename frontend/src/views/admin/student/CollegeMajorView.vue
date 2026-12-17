<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { fetchColleges, fetchMajors, saveCollege, saveMajor } from '@/api/org'
import { compactParams, toList } from '@/utils/data'

defineOptions({ name: 'CollegeMajorView' })

const colleges = ref([])
const majors = ref([])
const loading = ref(false)
const selectedCollegeId = ref('')

const collegeVisible = ref(false)
const collegeSaving = ref(false)
const collegeFormRef = ref()
const collegeForm = reactive({ id: null, name: '', code: '', status: 1 })

const majorVisible = ref(false)
const majorSaving = ref(false)
const majorFormRef = ref()
const majorForm = reactive({ id: null, collegeId: null, name: '', code: '', status: 1 })

const collegeRules = {
  name: [{ required: true, message: '请输入学院名称', trigger: 'blur' }],
  code: [{ required: true, message: '请输入学院代码', trigger: 'blur' }]
}

const majorRules = {
  collegeId: [{ required: true, message: '请选择所属学院', trigger: 'change' }],
  name: [{ required: true, message: '请输入专业名称', trigger: 'blur' }],
  code: [{ required: true, message: '请输入专业代码', trigger: 'blur' }]
}

const filteredMajors = computed(() => {
  if (!selectedCollegeId.value) {
    return majors.value
  }
  return majors.value.filter((item) => Number(item.collegeId) === Number(selectedCollegeId.value))
})

async function loadColleges() {
  loading.value = true
  try {
    colleges.value = toList(await fetchColleges({}))
  } catch {
    colleges.value = []
  } finally {
    loading.value = false
  }
}

async function loadMajors() {
  try {
    majors.value = toList(await fetchMajors(compactParams({ collegeId: selectedCollegeId.value })))
  } catch {
    majors.value = []
  }
}

function openCollegeCreate() {
  Object.assign(collegeForm, { id: null, name: '', code: '', status: 1 })
  collegeVisible.value = true
}

function openCollegeEdit(row) {
  Object.assign(collegeForm, {
    id: row.id,
    name: row.name || '',
    code: row.code || '',
    status: Number(row.status ?? 1)
  })
  collegeVisible.value = true
}

async function submitCollege() {
  if (!collegeFormRef.value) {
    return
  }
  const valid = await collegeFormRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  collegeSaving.value = true
  try {
    await saveCollege({ ...collegeForm })
    ElMessage.success(collegeForm.id ? '学院已更新' : '学院已创建')
    collegeVisible.value = false
    await loadColleges()
  } finally {
    collegeSaving.value = false
  }
}

async function toggleCollegeStatus(row) {
  const next = Number(row.status) === 1 ? 0 : 1
  await saveCollege({ ...row, status: next })
  ElMessage.success(next === 1 ? '学院已启用' : '学院已停用')
  await loadColleges()
}

function openMajorCreate() {
  Object.assign(majorForm, {
    id: null,
    collegeId: selectedCollegeId.value || null,
    name: '',
    code: '',
    status: 1
  })
  majorVisible.value = true
}

function openMajorEdit(row) {
  Object.assign(majorForm, {
    id: row.id,
    collegeId: row.collegeId ?? null,
    name: row.name || '',
    code: row.code || '',
    status: Number(row.status ?? 1)
  })
  majorVisible.value = true
}

async function submitMajor() {
  if (!majorFormRef.value) {
    return
  }
  const valid = await majorFormRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  majorSaving.value = true
  try {
    await saveMajor({ ...majorForm })
    ElMessage.success(majorForm.id ? '专业已更新' : '专业已创建')
    majorVisible.value = false
    await loadMajors()
  } finally {
    majorSaving.value = false
  }
}

async function toggleMajorStatus(row) {
  const next = Number(row.status) === 1 ? 0 : 1
  await saveMajor({ ...row, status: next })
  ElMessage.success(next === 1 ? '专业已启用' : '专业已停用')
  await loadMajors()
}

watch(selectedCollegeId, loadMajors)

onMounted(async () => {
  await Promise.all([loadColleges(), loadMajors()])
})
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">学院专业管理</h2>
      <span class="page-sub">两级组织架构：学院 → 专业；已产生业务数据时仅可停用</span>
    </div>
    <el-row :gutter="16">
      <el-col :xs="24" :lg="11">
        <el-card shadow="never">
          <template #header>
            <div class="page-toolbar" style="justify-content: space-between">
              <span>学院</span>
              <el-button type="primary" size="small" @click="openCollegeCreate">新增学院</el-button>
            </div>
          </template>
          <BaseTable :data="colleges" :loading="loading" empty-text="暂无学院">
            <el-table-column prop="name" label="学院名称" min-width="120" />
            <el-table-column prop="code" label="代码" width="80" />
            <el-table-column label="状态" width="80">
              <template #default="{ row }">
                <StatusTag type="groupStatus" :value="row.status" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="170">
              <template #default="{ row }">
                <el-button size="small" type="primary" plain @click="openCollegeEdit(row)">
                  编辑
                </el-button>
                <ConfirmButton
                  :type="Number(row.status) === 1 ? 'danger' : 'success'"
                  size="small"
                  plain
                  :button-text="Number(row.status) === 1 ? '停用' : '启用'"
                  :confirm-text="Number(row.status) === 1 ? '确定停用该学院吗？' : '确定启用该学院吗？'"
                  :action="() => toggleCollegeStatus(row)"
                />
              </template>
            </el-table-column>
          </BaseTable>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="13">
        <el-card shadow="never">
          <template #header>
            <div class="page-toolbar" style="justify-content: space-between">
              <span>专业</span>
              <div class="page-toolbar">
                <el-select
                  v-model="selectedCollegeId"
                  placeholder="全部学院"
                  clearable
                  size="small"
                  style="width: 140px"
                >
                  <el-option
                    v-for="item in colleges"
                    :key="item.id"
                    :label="item.name"
                    :value="item.id"
                  />
                </el-select>
                <el-button type="primary" size="small" @click="openMajorCreate">新增专业</el-button>
              </div>
            </div>
          </template>
          <BaseTable :data="filteredMajors" empty-text="暂无专业">
            <el-table-column prop="name" label="专业名称" min-width="120" />
            <el-table-column prop="code" label="代码" width="80" />
            <el-table-column label="所属学院" min-width="110">
              <template #default="{ row }">{{ row.collegeName || '—' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="80">
              <template #default="{ row }">
                <StatusTag type="groupStatus" :value="row.status" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="170">
              <template #default="{ row }">
                <el-button size="small" type="primary" plain @click="openMajorEdit(row)">
                  编辑
                </el-button>
                <ConfirmButton
                  :type="Number(row.status) === 1 ? 'danger' : 'success'"
                  size="small"
                  plain
                  :button-text="Number(row.status) === 1 ? '停用' : '启用'"
                  :confirm-text="Number(row.status) === 1 ? '确定停用该专业吗？' : '确定启用该专业吗？'"
                  :action="() => toggleMajorStatus(row)"
                />
              </template>
            </el-table-column>
          </BaseTable>
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="collegeVisible" :title="collegeForm.id ? '编辑学院' : '新增学院'" width="440px">
      <el-form ref="collegeFormRef" :model="collegeForm" :rules="collegeRules" label-width="80px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="collegeForm.name" placeholder="学院名称" />
        </el-form-item>
        <el-form-item label="代码" prop="code">
          <el-input v-model="collegeForm.code" placeholder="学院代码" />
        </el-form-item>
        <el-form-item label="启用状态">
          <el-switch v-model="collegeForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="collegeVisible = false">取消</el-button>
        <el-button type="primary" :loading="collegeSaving" @click="submitCollege">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="majorVisible" :title="majorForm.id ? '编辑专业' : '新增专业'" width="460px">
      <el-form ref="majorFormRef" :model="majorForm" :rules="majorRules" label-width="90px">
        <el-form-item label="所属学院" prop="collegeId">
          <el-select v-model="majorForm.collegeId" placeholder="请选择学院" style="width: 100%">
            <el-option
              v-for="item in colleges"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="名称" prop="name">
          <el-input v-model="majorForm.name" placeholder="专业名称" />
        </el-form-item>
        <el-form-item label="代码" prop="code">
          <el-input v-model="majorForm.code" placeholder="专业代码" />
        </el-form-item>
        <el-form-item label="启用状态">
          <el-switch v-model="majorForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="majorVisible = false">取消</el-button>
        <el-button type="primary" :loading="majorSaving" @click="submitMajor">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>
