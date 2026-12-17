import { createRouter, createWebHistory } from 'vue-router'
import { ROLE } from '@/constants/dictionary'
import { setupRouterGuards } from './guards'

const routes = [
  { path: '/', redirect: '/login' },
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/auth/LoginView.vue'),
    meta: { public: true }
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/auth/RegisterView.vue'),
    meta: { public: true }
  },
  {
    path: '/events',
    name: 'EventList',
    component: () => import('@/views/event/EventListView.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/events/:id',
    name: 'EventDetail',
    component: () => import('@/views/event/EventDetailView.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/my/registrations',
    name: 'MyRegistration',
    component: () => import('@/views/event/MyRegistrationView.vue'),
    meta: { roles: [ROLE.STUDENT] }
  },
  {
    path: '/profile',
    name: 'Profile',
    component: () => import('@/views/profile/ProfileView.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/referee/checkin',
    name: 'Checkin',
    component: () => import('@/views/referee/CheckinView.vue'),
    meta: { roles: [ROLE.ADMIN, ROLE.REFEREE] }
  },
  {
    path: '/referee/results',
    name: 'ResultInput',
    component: () => import('@/views/referee/ResultInputView.vue'),
    meta: { roles: [ROLE.ADMIN, ROLE.REFEREE] }
  },
  {
    path: '/results',
    name: 'Result',
    component: () => import('@/views/result/ResultView.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/admin/dashboard',
    name: 'Dashboard',
    component: () => import('@/views/admin/DashboardView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/events',
    name: 'EventManage',
    component: () => import('@/views/admin/event/EventManageView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/events/:id/groups',
    name: 'GroupManage',
    component: () => import('@/views/admin/event/GroupManageView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/registrations',
    name: 'RegistrationReview',
    component: () => import('@/views/admin/event/RegistrationReviewView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/stats',
    name: 'Stats',
    component: () => import('@/views/admin/stats/StatsView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/students',
    name: 'StudentManage',
    component: () => import('@/views/admin/student/StudentManageView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/org',
    name: 'CollegeMajor',
    component: () => import('@/views/admin/student/CollegeMajorView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/run/tasks',
    name: 'RunTaskConfig',
    component: () => import('@/views/admin/run/RunTaskConfigView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/run/routes',
    name: 'RouteCheckpoint',
    component: () => import('@/views/admin/run/RouteCheckpointView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/run/records',
    name: 'RunRecordReview',
    component: () => import('@/views/admin/run/RunRecordReviewView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/run/anomalies',
    name: 'AnomalyList',
    component: () => import('@/views/admin/run/AnomalyListView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/run',
    name: 'RunRecord',
    component: () => import('@/views/run/RunRecordView.vue'),
    meta: { roles: [ROLE.STUDENT] }
  },
  {
    path: '/admin/meet/items',
    name: 'MeetItemManage',
    component: () => import('@/views/admin/meet/MeetItemManageView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/meet/schedule',
    name: 'ScheduleEdit',
    component: () => import('@/views/admin/meet/ScheduleEditView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/meet/advancements',
    name: 'AdvancementManage',
    component: () => import('@/views/admin/meet/AdvancementManageView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/referee/meet/results',
    name: 'MeetResultInput',
    component: () => import('@/views/admin/meet/MeetResultInputView.vue'),
    meta: { roles: [ROLE.ADMIN, ROLE.REFEREE] }
  },
  {
    path: '/meet/publish',
    name: 'PublishPrint',
    component: () => import('@/views/admin/meet/PublishPrintView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/meet/feedback',
    name: 'FeedbackList',
    component: () => import('@/views/admin/meet/FeedbackListView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/admin/fitness/projects',
    name: 'FitnessProject',
    component: () => import('@/views/admin/fitness/FitnessProjectView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/referee/fitness/input',
    name: 'FitnessInput',
    component: () => import('@/views/admin/fitness/FitnessInputView.vue'),
    meta: { roles: [ROLE.ADMIN, ROLE.REFEREE] }
  },
  {
    path: '/admin/fitness/eligibility',
    name: 'EligibilityReview',
    component: () => import('@/views/admin/fitness/EligibilityReviewView.vue'),
    meta: { roles: [ROLE.ADMIN] }
  },
  {
    path: '/my/fitness',
    name: 'MyFitness',
    component: () => import('@/views/fitness/MyFitnessView.vue'),
    meta: { roles: [ROLE.STUDENT] }
  },
  {
    path: '/meet/publish/print',
    name: 'ResultPrint',
    component: () => import('@/views/meet/ResultPrintView.vue'),
    meta: { roles: [ROLE.ADMIN], layout: 'print' }
  }
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

setupRouterGuards(router)

export { routes }
export default router
