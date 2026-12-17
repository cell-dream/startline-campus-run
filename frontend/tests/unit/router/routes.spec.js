import { describe, expect, it } from 'vitest'
import { ROLE } from '@/constants/dictionary'
import { routes } from '@/router'

const pageRoutes = routes.filter((route) => typeof route.name === 'string')

const expectedPageNames = [
  'Login',
  'Register',
  'EventList',
  'EventDetail',
  'MyRegistration',
  'Profile',
  'Checkin',
  'ResultInput',
  'Result',
  'Dashboard',
  'EventManage',
  'GroupManage',
  'RegistrationReview',
  'Stats',
  'StudentManage',
  'CollegeMajor',
  'RunTaskConfig',
  'RouteCheckpoint',
  'RunRecordReview',
  'AnomalyList',
  'RunRecord',
  'MeetItemManage',
  'ScheduleEdit',
  'AdvancementManage',
  'MeetResultInput',
  'PublishPrint',
  'FeedbackList',
  'FitnessProject',
  'FitnessInput',
  'EligibilityReview',
  'MyFitness',
  'ResultPrint'
]

const findRoute = (name) => routes.find((route) => route.name === name)

describe('路由架构', () => {
  it('覆盖页面清单中的 32 个页面', () => {
    expect(pageRoutes).toHaveLength(32)
    expect(pageRoutes.map((route) => route.name).sort()).toEqual([...expectedPageNames].sort())
  })

  it('页面路径与名称唯一', () => {
    expect(new Set(pageRoutes.map((route) => route.path)).size).toBe(32)
    expect(new Set(pageRoutes.map((route) => route.name)).size).toBe(32)
  })

  it('页面组件全部懒加载', () => {
    pageRoutes.forEach((route) => {
      expect(typeof route.component).toBe('function')
    })
  })

  it('认证与角色元信息符合路由总表', () => {
    expect(findRoute('EventList').meta).toEqual({ requiresAuth: true })
    expect(findRoute('MyRegistration').meta).toEqual({ roles: [ROLE.STUDENT] })
    expect(findRoute('MyFitness').meta).toEqual({ roles: [ROLE.STUDENT] })
    expect(findRoute('Dashboard').meta).toEqual({ roles: [ROLE.ADMIN] })
    expect(findRoute('Checkin').meta).toEqual({ roles: [ROLE.ADMIN, ROLE.REFEREE] })
    expect(findRoute('ResultInput').meta).toEqual({ roles: [ROLE.ADMIN, ROLE.REFEREE] })
    expect(findRoute('MeetResultInput').meta).toEqual({ roles: [ROLE.ADMIN, ROLE.REFEREE] })
    expect(findRoute('FitnessInput').meta).toEqual({ roles: [ROLE.ADMIN, ROLE.REFEREE] })
  })

  it('P-32 打印页使用独立布局', () => {
    expect(findRoute('ResultPrint').meta).toEqual({ roles: [ROLE.ADMIN], layout: 'print' })
  })
})
