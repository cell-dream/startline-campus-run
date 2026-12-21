<script setup>
import { onMounted, reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchCaptcha, login as apiLogin } from '@/api/auth'
import SliderCaptcha from '@/components/business/SliderCaptcha.vue'
import { getRoleHome } from '@/router/guards'
import { useUserStore } from '@/stores/user'
import { normalizeCaptchaImage } from '@/utils/sliderCaptcha'

defineOptions({ name: 'LoginView' })

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const formRef = ref()
const sliderRef = ref()
const submitting = ref(false)
const captchaLoading = ref(false)

const captchaKey = ref('')
const bgImage = ref('')
const pieceImage = ref('')
const bgWidth = ref(300)
const bgHeight = ref(160)
const pieceSize = ref(46)
const pieceY = ref(0)
const captchaX = ref(null)

const form = reactive({
  username: '',
  password: ''
})

const rules = {
  username: [{ required: true, message: '请输入学号或用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

function normalizeCaptcha(data) {
  return {
    captchaKey: data?.captchaKey ?? '',
    bgImage: normalizeCaptchaImage(data?.bgImage),
    pieceImage: normalizeCaptchaImage(data?.pieceImage),
    bgWidth: Number(data?.bgWidth) || 300,
    bgHeight: Number(data?.bgHeight) || 160,
    pieceSize: Number(data?.pieceSize) || 46,
    pieceY: Number(data?.pieceY) || 0
  }
}

async function loadCaptcha() {
  captchaLoading.value = true
  captchaX.value = null
  try {
    const data = await fetchCaptcha()
    const captcha = normalizeCaptcha(data)
    captchaKey.value = captcha.captchaKey
    bgImage.value = captcha.bgImage
    pieceImage.value = captcha.pieceImage
    bgWidth.value = captcha.bgWidth
    bgHeight.value = captcha.bgHeight
    pieceSize.value = captcha.pieceSize
    pieceY.value = captcha.pieceY
    sliderRef.value?.reset()
  } catch {
    captchaKey.value = ''
    bgImage.value = ''
    pieceImage.value = ''
    sliderRef.value?.reset()
  } finally {
    captchaLoading.value = false
  }
}

async function submit() {
  if (submitting.value) {
    return
  }
  if (captchaX.value === null) {
    ElMessage.warning('请先拖动滑块完成拼图')
    return
  }
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  submitting.value = true
  try {
    const data = await apiLogin({
      username: form.username.trim(),
      password: form.password,
      captchaKey: captchaKey.value,
      captchaX: captchaX.value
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
    captchaX.value = null
    sliderRef.value?.reset()
    await loadCaptcha()
  } finally {
    submitting.value = false
  }
}

function handleSlideConfirm(x) {
  captchaX.value = x
  submit()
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
          <el-form-item label="安全验证">
            <SliderCaptcha
              ref="sliderRef"
              :captcha-key="captchaKey"
              :bg-image="bgImage"
              :piece-image="pieceImage"
              :bg-width="bgWidth"
              :bg-height="bgHeight"
              :piece-size="pieceSize"
              :piece-y="pieceY"
              :loading="captchaLoading"
              @confirm="handleSlideConfirm"
              @refresh="loadCaptcha"
            />
          </el-form-item>
          <el-button
            class="auth-form__submit"
            type="primary"
            :loading="submitting"
            @click="submit"
          >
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
