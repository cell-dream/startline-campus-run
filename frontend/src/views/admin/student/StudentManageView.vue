<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import BasePagination from '@/components/base/BasePagination.vue'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import ImportDialog from '@/components/business/ImportDialog.vue'
import { fetchColleges, fetchMajors } from '@/api/org'
import {
  fetchStudentTemplate,
  fetchStudents,
  importStudents,
  saveStudent,
  updateStudentStatus
} from '@/api/student'
import { useTable } from '@/composables/useTable'
import { compactParams, toList } from '@/utils/data'

defineOptions({ name: 'StudentManageView' })

const colleges = ref([])
const majors = ref([])

const { loading, list, total, pagination, query, search, reset, load, handlePageChange, handleSizeChange } =
  useTable((params) => fetchStudents(compactParams(params)), {
    initialQuery: { keyword: '', collegeId: '', majorId: '' }
  })

const dialogVisible = ref(false)
const importVisible = ref(false)
const saving = ref(false)
const formRef = ref()

const form = reactive({
  id: null,
  username: '',
  realName: '',
  studentNo: '',
  gender: 1,
  collegeId: null,
  majorId: null,
  className: '',
  phone: ''
})

const rules = {
  username: [{ required: true, message: '请输入登录账号', trigger: 'blur' }],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  studentNo: [{ required: true, message: '请输入学号', trigger: 'blur' }],
  collegeId: [{ required: true, message: '请选择学院', trigger: 'change' }],
  majorId: [{ required: true, message: '请选择专业', trigger: 'change' }],
  className: [{ required: true, message: '请输入班级', trigger: 'blur' }]
}

const queryMajors = computed(() => {
  if (!query.collegeId) {
    return majors.value
  }
  return majors.value.filter((item) => Number(item.collegeId) === Number(query.collegeId))
})

const dialogMajors = computed(() =>
  majors.value.filter((item) => Number(item.collegeId) === Number(form.collegeId))
)

async function loadOrg() {
  try {
    const [collegeData, majorData] = await Promise.all([
      fetchColleges({}, { silent: true }),
      fetchMajors({}, { silent: true })
    ])
    colleges.value = toList(collegeData)
    majors.value = toList(majorData)
  } catch {
    colleges.value = []
    majors.value = []
  }
}

function resetForm() {
  Object.assign(form, {
    id: null,
    username: '',
    realName: '',
    studentNo: '',
    gender: 1,
    collegeId: null,
    majorId: null,
    className: '',
    phone: ''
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
    username: row.username || '',
    realName: row.realName || '',
    studentNo: row.studentNo || '',
    gender: Number(row.gender ?? 1),
    collegeId: row.collegeId ?? null,
    majorId: row.majorId ?? null,
    className: row.className || '',
    phone: row.phone || ''
  })
  dialogVisible.value = true
}

function handleDialogCollegeChange() {
  form.majorId = null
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
    await saveStudent({ ...form })
    ElMessage.success(form.id ? '学生信息已更新' : '学生已创建')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row) {
  const next = Number(row.status) === 1 ? 0 : 1
  await updateStudentStatus({ id: row.id, status: next })
  ElMessage.success(next === 1 ? '已启用' : '已禁用')
  await load()
}

function handleImported() {
  load()
}

onMounted(loadOrg)
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">学生信息管理</h2>
      <div class="page-toolbar">
        <el-button type="primary" @click="openCreate">新增学生</el-button>
        <el-button type="success" plain @click="importVisible = true">批量导入</el-button>
      </div>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-input
          v-model="query.keyword"
          placeholder="姓名 / 学号 / 账号"
          clearable
          @keyup.enter="search"
        />
        <el-select v-model="query.collegeId" placeholder="学院" clearable>
          <el-option
            v-for="item in colleges"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
        <el-select v-model="query.majorId" placeholder="专业" clearable>
          <el-option
            v-for="item in queryMajors"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <BaseTable :data="list" :loading="loading" empty-text="暂无学生数据">
        <el-table-column prop="studentNo" label="学号" width="110" />
        <el-table-column prop="realName" label="姓名" width="100" />
        <el-table-column label="性别" width="70">
          <template #default="{ row }">{{ row.gender === 2 ? '女' : row.gender === 1 ? '男' : '—' }}</template>
        </el-table-column>
        <el-table-column prop="username" label="账号" width="110" />
        <el-table-column prop="collegeName" label="学院" min-width="120" />
        <el-table-column prop="majorName" label="专业" min-width="120" />
        <el-table-column prop="className" label="班级" width="130" />
        <el-table-column prop="phone" label="手机号" width="120" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <StatusTag type="userStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" plain @click="openEdit(row)">编辑</el-button>
            <ConfirmButton
              :type="Number(row.status) === 1 ? 'danger' : 'success'"
              size="small"
              plain
              :button-text="Number(row.status) === 1 ? '禁用' : '启用'"
              :confirm-text="Number(row.status) === 1 ? '确定禁用该学生账号吗？' : '确定启用该学生账号吗？'"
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑学生' : '新增学生'" width="540px">
      <p v-if="!form.id" class="muted" style="margin-bottom: 10px">
        新增学生默认初始密码为 123456，请提醒学生登录后及时修改。
      </p>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="账号" prop="username">
          <el-input v-model="form.username" placeholder="登录账号" />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="form.realName" placeholder="真实姓名" />
        </el-form-item>
        <el-form-item label="学号" prop="studentNo">
          <el-input v-model="form.studentNo" placeholder="学号" />
        </el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="form.gender">
            <el-radio :value="1">男</el-radio>
            <el-radio :value="2">女</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="学院" prop="collegeId">
          <el-select
            v-model="form.collegeId"
            placeholder="请选择学院"
            style="width: 100%"
            @change="handleDialogCollegeChange"
          >
            <el-option
              v-for="item in colleges"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="专业" prop="majorId">
          <el-select v-model="form.majorId" placeholder="请选择专业" style="width: 100%">
            <el-option
              v-for="item in dialogMajors"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="班级" prop="className">
          <el-input v-model="form.className" placeholder="如：软件技术2501" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.phone" maxlength="11" placeholder="手机号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <ImportDialog
      v-model="importVisible"
      title="批量导入学生"
      template-name="学生导入模板.xlsx"
      :download-template="fetchStudentTemplate"
      :submit-import="importStudents"
      @imported="handleImported"
    />
  </section>
</template>
