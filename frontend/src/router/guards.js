import { ElMessage } from 'element-plus'
import { ROLE } from '@/constants/dictionary'
import { useUserStore } from '@/stores/user'

const ROLE_HOME = {
  [ROLE.STUDENT]: '/events',
  [ROLE.ADMIN]: '/admin/dashboard',
  [ROLE.REFEREE]: '/referee/checkin'
}

export function getRoleHome(role) {
  return ROLE_HOME[role] ?? '/events'
}

export function setupRouterGuards(router) {
  router.beforeEach((to) => {
    const user = useUserStore()

    if (to.name === 'Login' && user.isLogin) {
      return getRoleHome(user.role)
    }

    const requiresAuth = to.meta.requiresAuth === true || Array.isArray(to.meta.roles)
    if (requiresAuth && !user.isLogin) {
      return { path: '/login', query: { redirect: to.fullPath } }
    }

    if (Array.isArray(to.meta.roles) && !to.meta.roles.includes(user.role)) {
      ElMessage.warning('没有权限访问该页面')
      return getRoleHome(user.role)
    }

    return true
  })
}
