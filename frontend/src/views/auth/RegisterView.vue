<script setup>
import { onMounted, reactive, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchPublicKey, registerStudent } from '@/api/auth'
import { fetchPublicColleges, fetchPublicMajors } from '@/api/org'
import { toList } from '@/utils/data'
import { encryptPassword } from '@/utils/passwordCrypto'
import { isPhone, isStudentNo } from '@/utils/validate'

defineOptions({ name: 'RegisterView' })

const router = useRouter()
const formRef = ref()
const submitting = ref(false)
const colleges = ref([])
const majors = ref([])
const publicKey = ref('')

const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  realName: '',
  studentNo: '',
  gender: 1,
  collegeId: null,
  majorId: null,
  className: '',
  phone: ''
})

function validateConfirm(rule, value, callback) {
  if (value !== form.password) {
    callback(new Error('两次输入的密码不一致'))
    return
  }
  callback()
}

function validateStudentNo(rule, value, callback) {
  if (!isStudentNo(value)) {
    callback(new Error('学号为 4-20 位数字或字母'))
    return
  }
  callback()
}

function validatePhone(rule, value, callback) {
  if (!isPhone(value)) {
    callback(new Error('手机号格式不正确'))
    return
  }
  callback()
}

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 4, max: 20, message: '用户名长度为 4-20 位', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度为 6-32 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  studentNo: [
    { required: true, message: '请输入学号', trigger: 'blur' },
    { validator: validateStudentNo, trigger: 'blur' }
  ],
  collegeId: [{ required: true, message: '请选择学院', trigger: 'change' }],
  majorId: [{ required: true, message: '请选择专业', trigger: 'change' }],
  className: [{ required: true, message: '请输入班级', trigger: 'blur' }],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { validator: validatePhone, trigger: 'blur' }
  ]
}

async function loadColleges() {
  try {
    const data = await fetchPublicColleges({}, { silent: true })
    colleges.value = toList(data)
  } catch {
    colleges.value = []
  }
}

async function handleCollegeChange() {
  form.majorId = null
  majors.value = []
  if (!form.collegeId) {
    return
  }
  try {
    const data = await fetchPublicMajors({ collegeId: form.collegeId }, { silent: true })
    majors.value = toList(data)
  } catch {
    majors.value = []
  }
}

async function loadPublicKey() {
  if (publicKey.value) {
    return publicKey.value
  }
  const data = await fetchPublicKey()
  const key = data?.publicKey || data?.key || ''
  if (!key) {
    throw new Error('服务端未返回公钥')
  }
  publicKey.value = key
  return key
}

async function submit() {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  submitting.value = true
  let requestSent = false
  try {
    const key = await loadPublicKey()
    const encryptedPassword = await encryptPassword(form.password, key)
    requestSent = true
    await registerStudent({
      username: form.username.trim(),
      encryptedPassword,
      realName: form.realName.trim(),
      studentNo: form.studentNo.trim(),
      gender: form.gender,
      collegeId: form.collegeId,
      majorId: form.majorId,
      className: form.className.trim(),
      phone: form.phone.trim()
    })
    ElMessage.success('注册成功，请登录')
    await router.replace('/login')
  } catch {
    if (!requestSent) {
      ElMessage.error('密码加密失败，请刷新页面重试')
    }
    publicKey.value = ''
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadColleges()
  loadPublicKey().catch(() => {})
})
</script>

<template>
  <section class="page">
    <div class="auth-card" style="max-width: 760px; margin: 20px auto">
      <div class="auth-brand">
        <h1 class="auth-brand__title">学生注册</h1>
        <p class="auth-brand__sub">创建 StartLine 账号，开始报名校园体育赛事</p>
        <ul class="auth-brand__points">
          <li>学号、姓名与学院信息需真实填写</li>
          <li>密码至少 6 位，请妥善保管</li>
          <li>注册后即可登录报名赛事与提交长跑记录</li>
        </ul>
        <p class="auth-brand__demo">
          已有账号？<RouterLink to="/login" style="color: var(--sl-color-accent)">返回登录</RouterLink>
        </p>
      </div>
      <div class="auth-form">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" placeholder="4-20 位登录账号" clearable />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" type="password" placeholder="6-32 位" show-password />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirmPassword">
            <el-input
              v-model="form.confirmPassword"
              type="password"
              placeholder="再次输入密码"
              show-password
            />
          </el-form-item>
          <el-form-item label="真实姓名" prop="realName">
            <el-input v-model="form.realName" placeholder="请输入姓名" clearable />
          </el-form-item>
          <el-form-item label="学号" prop="studentNo">
            <el-input v-model="form.studentNo" placeholder="4-20 位数字或字母" clearable />
          </el-form-item>
          <el-form-item label="性别" prop="gender">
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
              @change="handleCollegeChange"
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
            <el-select v-model="form.majorId" placeholder="请先选择学院" style="width: 100%">
              <el-option
                v-for="item in majors"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="班级" prop="className">
            <el-input v-model="form.className" placeholder="如：软件技术2501" clearable />
          </el-form-item>
          <el-form-item label="手机号" prop="phone">
            <el-input v-model="form.phone" maxlength="11" placeholder="请输入手机号" clearable />
          </el-form-item>
          <el-button type="primary" :loading="submitting" @click="submit">提交注册</el-button>
        </el-form>
      </div>
    </div>
  </section>
</template>
