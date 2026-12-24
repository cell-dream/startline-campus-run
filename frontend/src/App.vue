<script setup>
import { computed, ref, watch } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { logout as apiLogout } from '@/api/auth'
import logoUrl from '@/assets/images/logo.svg'
import IntroCurtain from '@/components/base/IntroCurtain.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { ROLE } from '@/constants/dictionary'
import { useUserStore } from '@/stores/user'

defineOptions({ name: 'App' })

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const isPrint = computed(() => route.meta.layout === 'print')
const introVisible = ref(false)

// 登录成功后进入主页面时播放一次开场下拉幕布收起动效
watch(
  () => user.isLogin,
  (loggedIn) => {
    if (!loggedIn || isPrint.value) return
    let pending = false
    try {
      pending = sessionStorage.getItem('startline_intro_pending') === '1'
      sessionStorage.removeItem('startline_intro_pending')
    } catch {
      pending = false
    }
    if (pending) {
      introVisible.value = true
    }
  },
  { immediate: true }
)

const studentLinks = [
  { path: '/events', label: '赛事中心' },
  { path: '/my/registrations', label: '我的报名' },
  { path: '/results', label: '成绩查询' },
  { path: '/run', label: '阳光长跑' },
  { path: '/my/fitness', label: '我的体测' },
  { path: '/profile', label: '个人中心' }
]

const refereeLinks = [
  { path: '/referee/checkin', label: '检录签到' },
  { path: '/referee/results', label: '路跑成绩录入' },
  { path: '/referee/meet/results', label: '运动会成绩录入' },
  { path: '/referee/fitness/input', label: '体测成绩录入' },
  { path: '/results', label: '成绩查询' },
  { path: '/profile', label: '个人中心' }
]

const adminMenus = [
  {
    index: 'overview',
    title: '概览',
    children: [
      { path: '/admin/dashboard', label: '后台看板' },
      { path: '/admin/stats', label: '统计图表' }
    ]
  },
  {
    index: 'event',
    title: '赛事',
    children: [
      { path: '/admin/events', label: '赛事管理' },
      { path: '/admin/registrations', label: '报名审核' }
    ]
  },
  {
    index: 'student',
    title: '学生',
    children: [
      { path: '/admin/students', label: '学生管理' },
      { path: '/admin/org', label: '学院专业' }
    ]
  },
  {
    index: 'run',
    title: '长跑',
    children: [
      { path: '/admin/run/tasks', label: '任务配置' },
      { path: '/admin/run/routes', label: '路线打卡点' },
      { path: '/admin/run/records', label: '记录审核' },
      { path: '/admin/run/anomalies', label: '异常检测' }
    ]
  },
  {
    index: 'meet',
    title: '运动会',
    children: [
      { path: '/admin/meet/items', label: '比赛项目' },
      { path: '/admin/meet/schedule', label: '赛程编排' },
      { path: '/admin/meet/advancements', label: '晋级名单' },
      { path: '/meet/publish', label: '成绩公示' },
      { path: '/admin/meet/feedback', label: '反馈信息' }
    ]
  },
  {
    index: 'fitness',
    title: '体测',
    children: [
      { path: '/admin/fitness/projects', label: '项目标准' },
      { path: '/admin/fitness/eligibility', label: '补测审核' }
    ]
  }
]

async function handleLogout() {
  try {
    await apiLogout({ refreshToken: user.refreshToken })
  } catch {
    // 忽略退出接口异常，本地登录态照常清理
  } finally {
    user.clearSession()
    ElMessage.success('已退出登录')
    await router.replace('/login')
  }
}
</script>

<template>
  <div class="app-shell">
    <header v-if="!isPrint" class="app-header app-nav no-print">
      <div class="app-header__brand">
        <img class="app-header__logo" :src="logoUrl" alt="StartLine" />
        <span class="app-header__sub">校园体育综合服务平台</span>
      </div>
      <nav v-if="user.isLogin" class="app-header__nav">
        <el-menu
          v-if="user.role === ROLE.STUDENT"
          :default-active="route.path"
          mode="horizontal"
          router
          :ellipsis="false"
        >
          <el-menu-item v-for="link in studentLinks" :key="link.path" :index="link.path">
            {{ link.label }}
          </el-menu-item>
        </el-menu>
        <el-menu
          v-else-if="user.role === ROLE.ADMIN"
          :default-active="route.path"
          mode="horizontal"
          router
          :ellipsis="false"
        >
          <el-sub-menu v-for="group in adminMenus" :key="group.index" :index="group.index">
            <template #title>{{ group.title }}</template>
            <el-menu-item v-for="link in group.children" :key="link.path" :index="link.path">
              {{ link.label }}
            </el-menu-item>
          </el-sub-menu>
        </el-menu>
        <el-menu
          v-else-if="user.role === ROLE.REFEREE"
          :default-active="route.path"
          mode="horizontal"
          router
          :ellipsis="false"
        >
          <el-menu-item v-for="link in refereeLinks" :key="link.path" :index="link.path">
            {{ link.label }}
          </el-menu-item>
        </el-menu>
      </nav>
      <div class="app-header__user">
        <template v-if="user.isLogin">
          <span class="app-header__name">{{ user.realName || user.username }}</span>
          <StatusTag type="role" :value="user.role" />
          <el-button size="small" plain @click="handleLogout">退出</el-button>
        </template>
      </div>
    </header>
    <main class="app-main">
      <RouterView />
    </main>
  </div>
  <IntroCurtain v-if="introVisible && !isPrint" @done="introVisible = false" />
</template>

<style scoped>
.app-shell {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
}

.app-header {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  gap: 16px;
  align-items: center;
  height: var(--sl-header-height);
  padding: 0 20px;
  color: #f8fafc;
  background: #14532d;
}

.app-header__brand {
  display: flex;
  gap: 10px;
  align-items: center;
  white-space: nowrap;
}

.app-header__logo {
  height: 28px;
  width: auto;
}

.app-header__sub {
  font-size: 12px;
  color: #bbf7d0;
}

.app-header__nav {
  flex: 1;
  min-width: 0;
  --el-menu-bg-color: transparent;
  --el-menu-text-color: #e2e8f0;
  --el-menu-active-color: #fbbf24;
  --el-menu-hover-bg-color: rgba(255, 255, 255, 0.08);
  --el-menu-item-height: 56px;
}

.app-header__nav :deep(.el-menu) {
  border-bottom: none;
}

.app-header__user {
  display: flex;
  gap: 8px;
  align-items: center;
  white-space: nowrap;
}

.app-header__name {
  font-size: 13px;
}

.app-main {
  flex: 1;
  min-width: 0;
}
</style>
