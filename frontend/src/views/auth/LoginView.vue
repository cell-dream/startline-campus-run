<script setup>
import { onMounted, reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchCaptcha, login as apiLogin } from '@/api/auth'
import { getRoleHome } from '@/router/guards'
import { useUserStore } from '@/stores/user'

defineOptions({ name: 'LoginView' })

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const formRef = ref()
const loading = ref(false)
const captchaKey = ref('')
const captchaImage = ref('')

const form = reactive({
  username: '',
  password: '',
  captchaCode: ''
})

const rules = {
  username: [{ required: true, message: '请输入学号或用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  captchaCode: [
    { required: true, message: '请输入 4 位验证码', trigger: 'blur' },
    { min: 4, max: 4, message: '验证码为 4 位', trigger: 'blur' }
  ]
}

function normalizeCaptcha(data) {
  const key = data?.captchaKey ?? data?.key ?? ''
  const raw = data?.image ?? data?.captchaImage ?? data?.img ?? ''
  let image = raw
  if (raw && !String(raw).startsWith('data:') && !String(raw).startsWith('http')) {
    image = `data:image/png;base64,${raw}`
  }
  return { key, image }
}

async function loadCaptcha() {
  try {
    const data = await fetchCaptcha()
    const captcha = normalizeCaptcha(data)
    captchaKey.value = captcha.key
    captchaImage.value = captcha.image
  } catch {
    captchaImage.value = ''
  }
}

async function submit() {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  loading.value = true
  try {
    const data = await apiLogin({
      username: form.username.trim(),
      password: form.password,
      captchaKey: captchaKey.value,
      captchaCode: form.captchaCode.trim()
    })
    const info = data?.user || {}
    user.setSession({
      id: info.id ?? null,
      username: info.username ?? form.username.trim(),
      realName: info.realName ?? '',
      role: info.role ?? null,
      accessToken: data?.accessToken ?? '',
      refreshToken: data?.refreshToken ?? '',
      expireAt: Date.now() + 2 * 60 * 60 * 1000
    })
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    await router.replace(redirect || getRoleHome(user.role))
  } catch {
    form.captchaCode = ''
    await loadCaptcha()
  } finally {
    loading.value = false
  }
}

onMounted(loadCaptcha)
</script>

<template>
  <section class="auth-page">
    <div class="auth-card">
      <div class="auth-brand">
        <h1 class="auth-brand__title">StartLine</h1>
        <p class="auth-brand__sub">校园体育综合服务平台</p>
        <ul class="auth-brand__points">
          <li>校园路跑、阳光长跑、体测与运动会在线报名</li>
          <li>检录签到、成绩查询与排名一目了然</li>
          <li>管理员在线审核、编排与数据统计</li>
        </ul>
        <p class="auth-brand__demo">
          演示账号（密码 123456）<br />
          管理员 admin · 裁判 referee · 学生 20250101
        </p>
      </div>
      <div class="auth-form">
        <h2 class="auth-form__title">登录</h2>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
          <el-form-item label="账号" prop="username">
            <el-input v-model="form.username" placeholder="请输入学号或用户名" clearable />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              show-password
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-form-item label="图形验证码" prop="captchaCode">
            <div class="captcha-row">
              <el-input
                v-model="form.captchaCode"
                maxlength="4"
                placeholder="请输入 4 位验证码"
                @keyup.enter="submit"
              />
              <button type="button" class="captcha-box" title="点击刷新验证码" @click="loadCaptcha">
                <img v-if="captchaImage" :src="captchaImage" alt="图形验证码" />
                <span v-else>点击获取</span>
              </button>
            </div>
          </el-form-item>
          <el-button class="auth-form__submit" type="primary" :loading="loading" @click="submit">
            登 录
          </el-button>
        </el-form>
        <p class="auth-form__foot">
          还没有账号？<RouterLink to="/register">去注册</RouterLink>
        </p>
      </div>
    </div>
  </section>
</template>
