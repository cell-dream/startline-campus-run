<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import UploadFile from '@/components/base/UploadFile.vue'
import { fetchMe, updatePassword, updateProfile, uploadAvatar } from '@/api/auth'
import { statusLabel } from '@/constants/statusMeta'
import { useUserStore } from '@/stores/user'
import { isPhone } from '@/utils/validate'

defineOptions({ name: 'ProfileView' })

const router = useRouter()
const user = useUserStore()

const loading = ref(false)
const saving = ref(false)
const passwordSaving = ref(false)
const info = ref({})
const profileRef = ref()
const passwordRef = ref()

const profileForm = reactive({
  realName: '',
  phone: '',
  className: '',
  studentNo: '',
  username: ''
})

const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

function validatePhone(rule, value, callback) {
  if (!isPhone(value)) {
    callback(new Error('手机号格式不正确'))
    return
  }
  callback()
}

function validateConfirm(rule, value, callback) {
  if (value !== passwordForm.newPassword) {
    callback(new Error('两次输入的新密码不一致'))
    return
  }
  callback()
}

const profileRules = {
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { validator: validatePhone, trigger: 'blur' }
  ]
}

const passwordRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度为 6-32 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' }
  ]
}

async function loadProfile() {
  loading.value = true
  try {
    const data = await fetchMe()
    const me = data?.user || data || {}
    info.value = me
    profileForm.realName = me.realName || ''
    profileForm.phone = me.phone || ''
    profileForm.className = me.className || ''
    profileForm.studentNo = me.studentNo || ''
    profileForm.username = me.username || ''
    user.patchProfile({
      realName: me.realName || user.realName,
      avatar: me.avatar || ''
    })
  } finally {
    loading.value = false
  }
}

async function handleAvatar(file) {
  const data = await uploadAvatar(file)
  ElMessage.success('头像已上传')
  const url = data?.url || data?.avatar
  if (url) {
    info.value = { ...info.value, avatar: url }
    user.patchProfile({ avatar: url })
  }
}

async function saveProfile() {
  if (!profileRef.value) {
    return
  }
  const valid = await profileRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  saving.value = true
  try {
    await updateProfile({
      realName: profileForm.realName.trim(),
      phone: profileForm.phone.trim(),
      className: profileForm.className.trim()
    })
    ElMessage.success('资料已保存')
    await loadProfile()
  } finally {
    saving.value = false
  }
}

async function savePassword() {
  if (!passwordRef.value) {
    return
  }
  const valid = await passwordRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  passwordSaving.value = true
  try {
    await updatePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    ElMessage.success('密码修改成功，请重新登录')
    user.clearSession()
    await router.replace('/login')
  } finally {
    passwordSaving.value = false
  }
}

onMounted(loadProfile)
</script>

<template>
  <section v-loading="loading" class="page">
    <div class="page-header">
      <h2 class="page-title">个人中心</h2>
      <span class="page-sub">角色：{{ statusLabel('role', info.role) }}</span>
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :md="12">
        <el-card shadow="never">
          <template #header>基本资料</template>
          <div class="page-toolbar block-gap" style="margin-bottom: 12px">
            <el-avatar :size="56" :src="info.avatar || undefined">
              {{ (info.realName || info.username || 'S').slice(0, 1) }}
            </el-avatar>
            <UploadFile
              accept=".png,.jpg,.jpeg"
              :max-size="2 * 1024 * 1024"
              button-text="上传头像"
              tip="jpg / png，不超过 2MB"
              @select="handleAvatar"
            />
          </div>
          <el-form ref="profileRef" :model="profileForm" :rules="profileRules" label-width="80px">
            <el-form-item label="账号">
              <el-input :model-value="profileForm.username" disabled />
            </el-form-item>
            <el-form-item label="学号">
              <el-input :model-value="profileForm.studentNo" disabled placeholder="管理员无学号" />
            </el-form-item>
            <el-form-item label="真实姓名" prop="realName">
              <el-input v-model="profileForm.realName" placeholder="请输入真实姓名" />
            </el-form-item>
            <el-form-item label="学院">
              <el-input :model-value="info.collegeName || ''" disabled placeholder="—" />
            </el-form-item>
            <el-form-item label="专业">
              <el-input :model-value="info.majorName || ''" disabled placeholder="—" />
            </el-form-item>
            <el-form-item label="班级">
              <el-input v-model="profileForm.className" placeholder="请输入班级" />
            </el-form-item>
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="profileForm.phone" maxlength="11" placeholder="请输入手机号" />
            </el-form-item>
            <div class="form-actions">
              <el-button type="primary" :loading="saving" @click="saveProfile">保存资料</el-button>
            </div>
          </el-form>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="12">
        <el-card shadow="never">
          <template #header>修改密码</template>
          <el-form ref="passwordRef" :model="passwordForm" :rules="passwordRules" label-width="90px">
            <el-form-item label="原密码" prop="oldPassword">
              <el-input
                v-model="passwordForm.oldPassword"
                type="password"
                show-password
                placeholder="请输入原密码"
              />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input
                v-model="passwordForm.newPassword"
                type="password"
                show-password
                placeholder="6-32 位新密码"
              />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input
                v-model="passwordForm.confirmPassword"
                type="password"
                show-password
                placeholder="再次输入新密码"
              />
            </el-form-item>
            <el-alert
              type="info"
              :closable="false"
              show-icon
              title="修改密码后当前登录将失效，需要重新登录。"
              style="margin-bottom: 12px"
            />
            <div class="form-actions">
              <el-button type="primary" :loading="passwordSaving" @click="savePassword">
                修改密码
              </el-button>
            </div>
          </el-form>
        </el-card>
      </el-col>
    </el-row>
  </section>
</template>
