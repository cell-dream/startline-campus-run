// 状态字典的展示元数据：label + el-tag tone（成功=绿、待处理=橙、驳回/异常=红、中性=灰/蓝）
const STATUS_GROUPS = {
  role: {
    0: { label: '学生', tone: 'info' },
    1: { label: '管理员', tone: 'success' },
    2: { label: '裁判/录入员', tone: 'warning' }
  },
  userStatus: {
    0: { label: '禁用', tone: 'danger' },
    1: { label: '正常', tone: 'success' }
  },
  gender: {
    0: { label: '未知', tone: 'info' },
    1: { label: '男', tone: 'primary' },
    2: { label: '女', tone: 'success' }
  },
  genderLimit: {
    0: { label: '不限', tone: 'info' },
    1: { label: '限男', tone: 'primary' },
    2: { label: '限女', tone: 'success' }
  },
  eventType: {
    1: { label: '路跑', tone: 'primary' },
    2: { label: '运动会', tone: 'warning' },
    3: { label: '阳光长跑', tone: 'success' },
    4: { label: '体测', tone: 'info' }
  },
  eventStatus: {
    0: { label: '草稿', tone: 'info' },
    1: { label: '已发布', tone: 'success' },
    2: { label: '已结束', tone: 'info' },
    3: { label: '已下架', tone: 'danger' }
  },
  groupStatus: {
    0: { label: '已停用', tone: 'info' },
    1: { label: '启用', tone: 'success' }
  },
  registrationStatus: {
    0: { label: '待审核', tone: 'warning' },
    1: { label: '已通过', tone: 'success' },
    2: { label: '已驳回', tone: 'danger' },
    3: { label: '已退赛', tone: 'info' }
  },
  recheckStatus: {
    0: { label: '未复核', tone: 'info' },
    1: { label: '复核通过', tone: 'success' },
    2: { label: '复核不通过', tone: 'danger' }
  },
  checkinStatus: {
    0: { label: '未签到', tone: 'info' },
    1: { label: '已签到', tone: 'success' }
  },
  resultStatus: {
    0: { label: '未完赛', tone: 'warning' },
    1: { label: '完赛', tone: 'success' },
    2: { label: '弃赛', tone: 'danger' }
  },
  published: {
    0: { label: '未公示', tone: 'info' },
    1: { label: '已公示', tone: 'success' }
  },
  meetItemType: {
    0: { label: '径赛', tone: 'primary' },
    1: { label: '田赛', tone: 'warning' }
  },
  scheduleStatus: {
    0: { label: '待编排', tone: 'info' },
    1: { label: '已编排', tone: 'success' },
    2: { label: '进行中', tone: 'warning' },
    3: { label: '已结束', tone: 'info' }
  },
  round: {
    0: { label: '预赛', tone: 'info' },
    1: { label: '决赛', tone: 'warning' }
  },
  runRecordStatus: {
    0: { label: '待审核', tone: 'warning' },
    1: { label: '通过', tone: 'success' },
    2: { label: '驳回', tone: 'danger' },
    3: { label: '异常待处理', tone: 'danger' }
  },
  anomalyType: {
    0: { label: '无', tone: 'info' },
    1: { label: '配速超阈', tone: 'danger' },
    2: { label: '打卡缺序', tone: 'danger' },
    3: { label: '里程超限', tone: 'danger' },
    4: { label: '时间窗异常', tone: 'danger' }
  },
  anomalyHandleStatus: {
    0: { label: '待处理', tone: 'warning' },
    1: { label: '已判定无效', tone: 'info' },
    2: { label: '已恢复待审核', tone: 'success' }
  },
  taskStatus: {
    0: { label: '停用', tone: 'info' },
    1: { label: '启用', tone: 'success' }
  },
  routeStatus: {
    0: { label: '停用', tone: 'info' },
    1: { label: '启用', tone: 'success' }
  },
  fitnessRecordStatus: {
    1: { label: '有效', tone: 'success' },
    2: { label: '待补测', tone: 'warning' },
    3: { label: '免测', tone: 'info' }
  },
  eligibilityStatus: {
    0: { label: '未申请', tone: 'info' },
    1: { label: '待审核', tone: 'warning' },
    2: { label: '已通过', tone: 'success' },
    3: { label: '不通过', tone: 'danger' }
  },
  noticeStatus: {
    0: { label: '草稿', tone: 'info' },
    1: { label: '已发布', tone: 'success' },
    2: { label: '已下线', tone: 'danger' }
  },
  feedbackStatus: {
    0: { label: '待处理', tone: 'warning' },
    1: { label: '已回复', tone: 'success' },
    2: { label: '已关闭', tone: 'info' }
  }
}

export function statusMeta(type, value) {
  const group = STATUS_GROUPS[type]
  const key = value === null || value === undefined ? '' : String(value)
  if (group && group[key]) {
    return group[key]
  }
  return { label: '—', tone: 'info' }
}

export function statusLabel(type, value) {
  return statusMeta(type, value).label
}

export function statusOptions(type) {
  const group = STATUS_GROUPS[type] || {}
  return Object.keys(group).map((value) => ({ value: Number(value), label: group[value].label }))
}
