import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ROLE } from '@/constants/dictionary'
import { useUserStore } from '@/stores/user'

vi.mock('element-plus', () => ({
  ElMessage: { warning: vi.fn() }
}))

const { default: router } = await import('@/router')

describe('路由守卫', () => {
  beforeEach(async () => {
    window.localStorage.clear()
    setActivePinia(createPinia())
    await router.replace('/login')
  })

  it('未登录访问受保护页面时跳转登录并携带 redirect', async () => {
    await router.push('/events')

    expect(router.currentRoute.value.path).toBe('/login')
    expect(router.currentRoute.value.query.redirect).toBe('/events')
  })

  it('已登录学生访问后台页面时返回学生首页', async () => {
    const user = useUserStore()
    user.setSession({ role: ROLE.STUDENT, accessToken: 'student-token' })

    await router.push('/admin/dashboard')

    expect(router.currentRoute.value.path).toBe('/events')
  })

  it('已登录管理员访问登录页时跳转后台看板', async () => {
    const user = useUserStore()
    user.setSession({ role: ROLE.ADMIN, accessToken: 'admin-token' })

    await router.push('/register')
    await router.push('/login')

    expect(router.currentRoute.value.path).toBe('/admin/dashboard')
  })

  it('录入员可以进入检录签到页', async () => {
    const user = useUserStore()
    user.setSession({ role: ROLE.REFEREE, accessToken: 'referee-token' })

    await router.push('/referee/checkin')

    expect(router.currentRoute.value.path).toBe('/referee/checkin')
  })
})
