// Axios 实例：baseURL 取自 VITE_API_BASE_URL，统一处理 JWT、响应 {code, msg, data} 与 401/403。
import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { useUserStore } from '@/stores/user'

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 20000
})

request.interceptors.request.use((config) => {
  const user = useUserStore()
  if (user.accessToken) {
    config.headers.Authorization = `Bearer ${user.accessToken}`
  }
  return config
})

function redirectToLogin() {
  const current = router.currentRoute.value
  if (current.path === '/login' || current.path === '/register') {
    return
  }
  router.push({ path: '/login', query: { redirect: current.fullPath } })
}

function handleUnauthorized(message) {
  const user = useUserStore()
  user.clearSession()
  redirectToLogin()
  ElMessage.warning(message || '登录已过期，请重新登录')
}

request.interceptors.response.use(
  (response) => {
    if (response.config?.responseType === 'blob') {
      return response
    }
    const body = response.data || {}
    const silent = response.config?.silent === true
    if (body.code === 0) {
      return body.data
    }
    if (!silent) {
      if (body.code === 1002) {
        handleUnauthorized(body.msg)
      } else {
        ElMessage.error(body.msg || '操作失败')
      }
    }
    return Promise.reject(new Error(body.msg || '操作失败'))
  },
  (error) => {
    const silent = error.config?.silent === true
    if (!silent) {
      const status = error.response?.status
      const msg = error.response?.data?.msg
      if (status === 401) {
        handleUnauthorized(msg)
      } else if (status === 403) {
        ElMessage.error(msg || '没有权限执行此操作')
      } else if (status === 400) {
        ElMessage.error(msg || '请求参数有误')
      } else if (status === 500) {
        ElMessage.error(msg || '服务异常，请稍后重试')
      } else {
        ElMessage.error('网络异常，请稍后重试')
      }
    }
    return Promise.reject(error)
  }
)

export default request
