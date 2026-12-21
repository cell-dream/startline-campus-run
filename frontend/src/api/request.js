// Axios 实例：baseURL 取自 VITE_API_BASE_URL，统一处理 JWT、响应 {code, msg, data}、401 刷新与 blob 下载。
import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { useUserStore } from '@/stores/user'

const BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api'

const request = axios.create({
  baseURL: BASE_URL,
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

async function readBlobJson(blob) {
  if (typeof Blob === 'undefined' || !(blob instanceof Blob)) {
    return null
  }
  try {
    const text = await blob.text()
    return JSON.parse(text)
  } catch {
    return null
  }
}

function isJsonBlob(data) {
  return (
    typeof Blob !== 'undefined' &&
    data instanceof Blob &&
    String(data.type || '').toLowerCase().includes('application/json')
  )
}

function notifyCodeError(body, silent) {
  if (silent) {
    return
  }
  if (body.code === 1002) {
    handleUnauthorized(body.msg)
  } else if (body.code === 1003) {
    ElMessage.error(body.msg || '没有权限执行此操作')
  } else {
    ElMessage.error(body.msg || '操作失败')
  }
}

request.interceptors.response.use(
  async (response) => {
    const silent = response.config?.silent === true
    if (response.config?.responseType === 'blob') {
      const contentType = String(
        response.headers?.['content-type'] || response.data?.type || ''
      ).toLowerCase()
      if (contentType.includes('application/json')) {
        const body = (await readBlobJson(response.data)) || {}
        if (body.code === 0) {
          return response
        }
        notifyCodeError(body, silent)
        return Promise.reject(new Error(body.msg || '下载失败'))
      }
      return response
    }
    const body = response.data || {}
    if (body.code === 0) {
      return body.data
    }
    notifyCodeError(body, silent)
    return Promise.reject(new Error(body.msg || '操作失败'))
  },
  async (error) => {
    const config = error.config || {}
    const silent = config.silent === true
    const status = error.response?.status

    if (isJsonBlob(error.response?.data)) {
      const body = await readBlobJson(error.response.data)
      if (body) {
        error.response.data = body
      }
    }
    let msg = error.response?.data?.msg

    if (status === 401 && config._retry !== true) {
      const user = useUserStore()
      if (user.refreshToken) {
        config._retry = true
        try {
          const { data: refreshBody } = await axios.post(`${BASE_URL}/auth/refresh`, {
            refreshToken: user.refreshToken
          })
          if (refreshBody?.code === 0 && refreshBody.data?.accessToken) {
            const session = refreshBody.data
            user.setSession({
              id: session.user?.id ?? user.id,
              username: session.user?.username ?? user.username,
              realName: session.user?.realName ?? user.realName,
              role: session.user?.role ?? user.role,
              accessToken: session.accessToken,
              refreshToken: session.refreshToken || user.refreshToken,
              expireAt: Date.now() + 2 * 60 * 60 * 1000
            })
            if (config.headers && typeof config.headers.set === 'function') {
              config.headers.set('Authorization', `Bearer ${session.accessToken}`)
            } else {
              config.headers = {
                ...(config.headers || {}),
                Authorization: `Bearer ${session.accessToken}`
              }
            }
            return request(config)
          }
        } catch {
          // 刷新令牌失败后按登录失效处理
        }
      }
    }

    if (!silent) {
      if (status === 401) {
        handleUnauthorized(msg)
      } else if (status === 403) {
        ElMessage.error(msg || '没有权限执行此操作')
      } else if (status === 400) {
        ElMessage.error(msg || '请求参数有误')
      } else if (status === 500) {
        ElMessage.error(msg || '服务异常，请稍后重试')
      } else if (msg) {
        ElMessage.error(msg)
      } else {
        ElMessage.error('网络异常，请稍后重试')
      }
    }
    return Promise.reject(error)
  }
)

export default request
