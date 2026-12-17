# StartLine · 校园体育综合服务平台 — 前端开发文档

> **文档版本**：V3.1（网页端范围调整版）
> **上游依据**：《StartLine-整合文档》第 5/6/9/10 章（功能清单、模块需求说明、页面清单、接口契约）
> **适用对象**：孙肇宏（前端负责人）；后端对接人：文志宇
> **仓库**：[cell-dream/startline-campus-run](https://github.com/cell-dream/startline-campus-run) `frontend/` 目录

---

## 1. 前端定位与职责边界

**网页端是基于 Vue 3 的单页应用（浏览器访问），是本期唯一客户端，通过 `/api` 接口与 JWT 认证，负责 32 个页面的展示、交互与校验，响应解析遵循统一格式 `{code, msg, data}`；移动端接入为后续扩展方向。**

| 前端职责 | 边界（由后端承担） |
| --- | --- |
| 页面路由、表单校验、交互反馈、图表渲染、打印样式 | 业务规则的最终裁决（名额、约束、权限由后端判定） |
| 依据 JWT 载荷角色渲染菜单并执行路由守卫 | 权限拦截（前端隐藏仅为体验优化，安全由后端 401/403 保障） |
| 展示剩余名额与状态标签 | 并发扣减名额（后端条件更新） |
| 上传前的大小 / 类型预校验（≤2MB；导入文件 .xlsx ≤5MB） | 文件的服务端校验与保存（白名单 + UUID 重命名） |
| 径赛成绩展示层单位换算（m'ss"） | 成绩的数据库口径（秒）与换算工具（后端为准，前端换算仅用于输入回显） |
| 公示页 / 获奖页 / 秩序册的打印样式 | 公示数据的生成与缓存 |

职责划分原则：前端负责交互体验与输入的初步校验，业务正确性以后端返回结果为唯一依据。

## 2. 技术栈与版本

| 依赖 | 版本 | 用途 |
| --- | --- | --- |
| Vue | 3.x | 组合式 API（`<script setup>`） |
| Vite | 5.x/6.x | 开发服务器 + 构建；代理 `/api` → `http://localhost:8080` |
| Vue Router | 4.x | 路由与守卫 |
| Pinia | 2.x | 登录态与令牌管理（唯一全局 store） |
| Axios | 1.x | HTTP 封装（实例 + JWT 拦截器） |
| Element Plus | 2.x | UI 组件库 |
| ECharts | 5.x | 统计图表 |
| Node.js / npm | 24.21 / 11.19 | 本机已安装 |

> 版本以 `frontend/package.json` 锁定为准；引入新依赖须先评估其必要性。

## 3. 项目结构与命名规范

### 3.1 网页端完整目录树

```
frontend/
├─ package.json
├─ vite.config.js              # 开发代理 /api → http://localhost:8080
├─ index.html
├─ .eslintrc.cjs               # 代码规范（见 3.3）
├─ .prettierrc.json
└─ src/
   ├─ main.js                  # 挂载 Pinia / Router / ElementPlus / 全局样式
   ├─ App.vue                  # 全局布局：导航栏按角色渲染（0 学生 / 1 管理员 / 2 录入员）
   ├─ api/                     # 接口层：一个业务域一个文件，只导出函数
   │  ├─ request.js            # axios 实例 + JWT 拦截器 + 统一错误处理
   │  ├─ auth.js               # register / login / refresh / logout / me / password
   │  ├─ student.js            # 学生列表 / 保存 / 状态 / 导入 / 模板下载
   │  ├─ org.js                # 学院 / 专业
   │  ├─ event.js              # 赛事列表 / 详情 / 管理端赛事与组别
   │  ├─ registration.js       # 报名 / 我的报名 / 审核 / 复核
   │  ├─ referee.js            # 签到 / 签到名单 / 路跑成绩录入
   │  ├─ result.js             # 我的成绩 / 成绩榜 / 导出
   │  ├─ meet.js               # 运动会：项目 / 编排 / 秩序册 / 晋级 / 成绩 / 公示 / 反馈
   │  ├─ run.js                # 长跑：任务 / 路线 / 打卡点 / 记录 / 审核 / 异常
   │  ├─ fitness.js            # 体测：项目 / 标准 / 录入 / 重算 / 补测 / 二维码
   │  ├─ content.js            # 公告 / 问卷
   │  └─ stats.js              # 看板 / 图表数据
   ├─ constants/
   │  ├─ dictionary.js         # 状态字典（与整合文档附录 A 一一对应）
   │  └─ errorCodes.js         # 错误码表（附录 C）
   ├─ router/
   │  ├─ index.js              # 路由总表（懒加载）
   │  └─ guards.js             # 认证与角色守卫
   ├─ stores/
   │  └─ user.js               # user 信息 + accessToken / refreshToken 管理
   ├─ composables/
   │  └─ useTable.js           # 列表页通用逻辑：分页参数、loading、查询刷新
   ├─ utils/
   │  ├─ format.js             # 时间、配速（秒 → m'ss"）、径赛单位换算、学期格式
   │  ├─ validate.js           # 手机号、学号、经纬度等表单规则
   │  └─ print.js              # 打印：注入 print.css + window.print 封装
   ├─ styles/
   │  ├─ variables.scss        # 主题色、间距、字号 Token
   │  └─ print.css             # 打印专用样式（隐藏导航、分页控制）
   ├─ components/
   │  ├─ base/                 # 基础封装（对 Element Plus 的薄封装）
   │  │  ├─ BaseTable.vue
   │  │  ├─ BasePagination.vue
   │  │  ├─ StatusTag.vue      # type + value → 字典颜色标签
   │  │  ├─ ConfirmButton.vue  # 二次确认 + loading
   │  │  └─ UploadFile.vue     # 图片 / Excel 上传，前置校验
   │  └─ business/             # 业务组件（跨页面复用）
   │     ├─ EventCard.vue
   │     ├─ GroupTable.vue     # 组别表（名额 / 剩余 / 约束）
   │     ├─ ImportDialog.vue   # 通用 Excel 导入弹窗（模板下载 + 回执展示）
   │     ├─ ScheduleEditor.vue # 赛程编排表格（组次 / 道次 / 时间 / 场地）
   │     ├─ UnitConvertInput.vue # 径赛成绩输入（实时换算回显）
   │     ├─ QrCodeDialog.vue   # 二维码展示 / 缓存提示
   │     └─ RankTable.vue      # 成绩榜 / 获奖名单表格
   └─ views/                   # 页面组件，按业务域分目录（与页面清单 P-xx 对应）
      ├─ auth/
      │  ├─ LoginView.vue           # P-01
      │  └─ RegisterView.vue        # P-02
      ├─ event/
      │  ├─ EventListView.vue       # P-03
      │  ├─ EventDetailView.vue     # P-04
      │  └─ MyRegistrationView.vue  # P-05
      ├─ profile/
      │  └─ ProfileView.vue         # P-06
      ├─ result/
      │  └─ ResultView.vue          # P-09
      ├─ run/
      │  └─ RunRecordView.vue       # P-21
      ├─ fitness/
      │  └─ MyFitnessView.vue       # P-31
      └─ admin/
         ├─ DashboardView.vue           # P-10
         ├─ event/EventManageView.vue       # P-11
         ├─ event/GroupManageView.vue       # P-12
         ├─ event/RegistrationReviewView.vue # P-13
         ├─ stats/StatsView.vue             # P-14
         ├─ student/StudentManageView.vue   # P-15
         ├─ student/CollegeMajorView.vue    # P-16
         ├─ run/RunTaskConfigView.vue       # P-17
         ├─ run/RouteCheckpointView.vue     # P-18
         ├─ run/RunRecordReviewView.vue     # P-19
         ├─ run/AnomalyListView.vue         # P-20
         ├─ meet/MeetItemManageView.vue     # P-22
         ├─ meet/ScheduleEditView.vue       # P-23
         ├─ meet/AdvancementManageView.vue  # P-24
         ├─ meet/MeetResultInputView.vue    # P-25
         ├─ meet/PublishPrintView.vue       # P-26
         ├─ meet/FeedbackListView.vue       # P-27
         ├─ fitness/FitnessProjectView.vue  # P-28
         ├─ fitness/FitnessInputView.vue    # P-29
         └─ fitness/EligibilityReviewView.vue # P-30
```

> 移动端（UniApp / 小程序）为后续扩展方向：本期 `api/`、`components/`、`utils/` 保持客户端无关，不预留移动端目录。

### 3.2 命名与代码规范

| 对象 | 规范 | 示例 |
| --- | --- | --- |
| 页面组件 | PascalCase + `View` 后缀，一个页面一个文件 | `RegistrationReviewView.vue` |
| 基础组件 | PascalCase + `Base` 前缀 | `BaseTable.vue` |
| 业务组件 | PascalCase 多词命名 | `ScheduleEditor.vue` |
| api 文件 / 函数 | 文件 camelCase；函数动词前缀 fetch / create / update / delete / import | `fetchEvents`, `importStudents` |
| 变量 / ref | camelCase | `registrationList` |
| 常量 | UPPER_SNAKE_CASE，集中在 `constants/` | `MAX_IMPORT_SIZE = 5 * 1024 * 1024` |
| 路由 name | PascalCase，与组件名一致 | `RegistrationReview` |
| 组合式 API | 统一 `<script setup>`；单文件超过 300 行拆分子组件 | — |
| ESLint + Prettier | 提交前 `npm run lint` 无 error | — |

> 目录原则：仅创建当前开发所需的目录，避免提前创建空目录；新页面先在 `pages 清单`登记，再建文件。

## 4. 状态管理（Pinia）

```js
// src/stores/user.js
import { defineStore } from 'pinia'
import { apiLogin, apiRefresh, apiLogout } from '@/api/auth'

export const useUserStore = defineStore('user', {
  state: () => ({
    id: null, username: '', realName: '', role: null,
    accessToken: '', refreshToken: '', expireAt: 0,
  }),
  getters: {
    isLogin: (s) => !!s.accessToken,
    isAdmin: (s) => s.role === 1,
    isReferee: (s) => s.role === 2,
  },
  actions: {
    async login(form) { this.$patch(await apiLogin(form)) },
    async refresh() { this.$patch(await apiRefresh(this.refreshToken)) },
    async logout() { try { await apiLogout() } finally { this.$reset() } },
  },
})
```

**JWT 存取约定：**

1. accessToken / refreshToken 存 Pinia 并同步写入 `localStorage`（刷新页面恢复登录态）。
2. 请求前校验 `expireAt`：过期 5 分钟内先静默 `refresh()` 再发起请求；refresh 失效则跳登录页。
3. 角色 `role` 来自登录响应与 `GET /api/auth/me`，守卫只读 store，不自行解析 JWT。
4. 多标签页登录态：监听 `storage` 事件同步令牌变更，避免各标签页状态不一致。

## 5. 路由总表（32 个页面）

| 页面 | 路由 | 角色 | meta |
| --- | --- | --- | --- |
| P-01 登录页 | `/login` | 公开 | — |
| P-02 注册页 | `/register` | 公开 | — |
| P-03 赛事列表页 | `/events` | 登录 | `requiresAuth` |
| P-04 赛事详情与报名页 | `/events/:id` | 登录 | `requiresAuth` |
| P-05 我的报名页 | `/my/registrations` | 学生 | `roles: [0]` |
| P-06 个人中心页 | `/profile` | 登录 | `requiresAuth` |
| P-07 检录签到页 | `/referee/checkin` | 录入员 / 管理员 | `roles: [1, 2]` |
| P-08 成绩录入页 | `/referee/results` | 录入员 / 管理员 | `roles: [1, 2]` |
| P-09 成绩查询页 | `/results` | 登录 | `requiresAuth` |
| P-10 后台看板 | `/admin/dashboard` | 管理员 | `roles: [1]` |
| P-11 赛事管理页 | `/admin/events` | 管理员 | `roles: [1]` |
| P-12 组别管理页 | `/admin/events/:id/groups` | 管理员 | `roles: [1]` |
| P-13 报名审核页 | `/admin/registrations` | 管理员 | `roles: [1]` |
| P-14 统计图表页 | `/admin/stats` | 管理员 | `roles: [1]` |
| P-15 学生信息管理页 | `/admin/students` | 管理员 | `roles: [1]` |
| P-16 学院专业管理页 | `/admin/org` | 管理员 | `roles: [1]` |
| P-17 跑步任务配置页 | `/admin/run/tasks` | 管理员 | `roles: [1]` |
| P-18 打卡点与路线管理页 | `/admin/run/routes` | 管理员 | `roles: [1]` |
| P-19 跑步记录审核页 | `/admin/run/records` | 管理员 | `roles: [1]` |
| P-20 异常记录检测页 | `/admin/run/anomalies` | 管理员 | `roles: [1]` |
| P-21 长跑记录页（学生） | `/run` | 学生 | `roles: [0]` |
| P-22 运动会项目管理页 | `/admin/meet/items` | 管理员 | `roles: [1]` |
| P-23 赛程编排页 | `/admin/meet/schedule` | 管理员 | `roles: [1]` |
| P-24 晋级名单管理页 | `/admin/meet/advancements` | 管理员 | `roles: [1]` |
| P-25 运动会成绩录入页 | `/referee/meet/results` | 录入员 / 管理员 | `roles: [1, 2]` |
| P-26 成绩公示与获奖公示页 | `/meet/publish` | 管理员 | `roles: [1]` |
| P-27 反馈信息页 | `/admin/meet/feedback` | 管理员 | `roles: [1]` |
| P-28 体测项目管理页 | `/admin/fitness/projects` | 管理员 | `roles: [1]` |
| P-29 体测成绩录入页 | `/referee/fitness/input` | 录入员 / 管理员 | `roles: [1, 2]` |
| P-30 补测资格审核页 | `/admin/fitness/eligibility` | 管理员 | `roles: [1]` |
| P-31 我的体测成绩页 | `/my/fitness` | 学生 | `roles: [0]` |
| P-32 成绩榜打印样式页 | `/meet/publish/print` | 管理员 | `roles: [1]`，无导航布局 |

**全局守卫规则：**

1. 未登录访问 `requiresAuth` 页面 → 重定向 `/login` 并携带 `redirect` 参数。
2. 已登录访问 `/login` → 跳角色首页（学生 `/events`；录入员 `/referee/checkin`；管理员 `/admin/dashboard`）。
3. 角色不符 → 403 页或提示后回首页；路由全部懒加载（`() => import(...)`）。

## 6. 页面实现说明

> 每页说明核心元素、关键交互、调用接口与实现注意事项；14 个基础页沿用 V2 实现要点（见仓库历史文档），本节聚焦约定与新增页。

**基础页约定（P-01 ~ P-14）：**

1. 登录：验证码请求加时间戳防缓存；失败提示统一"用户名或密码错误"；成功后写入 store 与 localStorage，按 `redirect` 或角色跳转。
2. 注册 / 个人中心：校验提示到具体字段；学号只读；头像上传前置校验 jpg/png ≤ 2MB。
3. 赛事列表 / 详情：分页参数与 `{page, size, total, pages, list}` 一致；剩余名额由接口直接返回，前端不重复计算；约束不满足的组别禁用并标注原因（后端仍二次校验）。
4. 我的报名 / 审核：`StatusTag` 映射字典；取消与驳回二次确认；审核通过后展示复核结果列；"该报名已处理"提示后自动刷新。
5. 检录签到：输入框自动清空聚焦；四类异常提示与后端一致；名单每次核销后刷新。
6. 路跑成绩录入：时间输入换算为**秒**提交；完赛必填芯片成绩；列表页使用 `useTable`。
7. 成绩查询：配速显示 `m'ss"`；榜单只显示完赛选手；空数据占位。
8. 统计图表：口径以后端返回为准，切换维度复用同一 ECharts 实例 `setOption`。

**新增页要点：**

| 页面 | 要点与注意事项 | 主要接口 |
| --- | --- | --- |
| P-15 学生信息管理 | `ImportDialog` 通用导入弹窗：先下载模板 → 上传 .xlsx → 展示回执（总数 / 成功 / 逐行失败原因）；筛选学院 → 专业 → 班级三级联动；启用 / 禁用二次确认 | students 系列 |
| P-16 学院专业管理 | 两级联动表；已产生业务数据的学院 / 专业仅可停用（后端拒绝删除时展示原因） | colleges / majors |
| P-17 跑步任务配置 | 表单：有效日期区间、要求次数、单次里程下限 / 上限、配速阈值；保存后启停用 | run/tasks |
| P-18 打卡点与路线管理 | 路线下打卡点有序列表（拖拽排序或上移下移按钮）；经纬度输入校验；打卡点被记录引用时禁止删除 | run/routes, checkpoints |
| P-19 跑步记录审核 | 明细抽屉展示里程 / 时长 / 配速 / 打卡序列；通过 / 驳回（填原因）；批量驳回逐条提交 | run/records 审核 |
| P-20 异常记录检测 | 列表按异常类型筛选；展示检测命中的具体规则与数据；"判定无效 / 恢复待审核"二次确认 | run/anomalies |
| P-21 长跑记录（学生） | 顶部任务进度卡（已完成 / 要求次数）；提交表单选择路线 → 自动带出打卡点清单勾选；提交后展示"待审核 / 异常"状态与原因 | run/records |
| P-22 运动会项目管理 | 项目类型（径赛 / 田赛）切换不同表单（距离 / 器材）；晋级规则（前 N 名 + 最好成绩补足）录入 | meet/items |
| P-23 赛程编排 | "自动编排"按钮调用生成接口后进入可编辑表格（`ScheduleEditor`）；手工调整时间 / 组次 / 道次；保存时后端冲突校验失败需展示冲突项；"生成秩序册"跳预览（可打印） | meet/schedule, orderbook |
| P-24 晋级名单管理 | "按规则生成"（topN + 最好成绩）→ 预览 → 确认；Excel 导入覆盖前二次确认；导入留痕展示 | meet/advancements |
| P-25 运动会成绩录入 | `UnitConvertInput`：输入秒或 m'ss""双向换算实时回显；提交统一秒（0.01 精度）；返回名次与破纪录标记展示 | referee/meet/results, units/convert |
| P-26 / P-32 公示与打印 | 公示单 / 获奖名单（前 3 / 前 8）表格化展示；打印页使用独立布局（`print.css` 隐藏导航、控制分页），调用 `utils/print.js` | meet/results, awards |
| P-27 反馈信息 | 列表按状态筛选；回复后状态流转为"已回复" | meet/feedback |
| P-28 体测项目管理 | 项目 + 评分标准两块：标准按性别分行、阈值区间录入；"重算"按钮触发全量重算（需确认） | fitness/projects, standards, recalculate |
| P-29 体测成绩录入 | 按项目独立录入界面（解耦）；单条录入（学号 + 原始值）即时返回得分与等级；批量导入复用 `ImportDialog` | fitness/records |
| P-30 补测资格审核 | 不合格名单自动生成；审核通过 / 不通过填意见；补测成绩录入后重算 | fitness/eligibility |
| P-31 我的体测成绩 | 项目卡片式展示（原始值 / 得分 / 等级）+ 总分；二维码弹窗展示服务端 PNG；提示缓存与核验规则 | fitness/my, qr |

## 7. API 调用约定（request.js）

```js
// src/api/request.js
import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { useUserStore } from '@/stores/user'

const request = axios.create({ baseURL: '/api', timeout: 10000 })

request.interceptors.request.use(async (config) => {
  const user = useUserStore()
  // 令牌即将过期：先静默刷新
  if (user.accessToken && Date.now() > user.expireAt - 5 * 60 * 1000) {
    await user.refresh().catch(() => user.logout())
  }
  if (user.accessToken) config.headers.Authorization = `Bearer ${user.accessToken}`
  return config
})

request.interceptors.response.use(
  (res) => {
    const { code, msg, data } = res.data
    if (code !== 0) {
      ElMessage.error(msg || '操作失败')
      return Promise.reject(new Error(msg))
    }
    return data           // 调用方直接拿 data
  },
  (err) => {
    const status = err.response?.status
    if (status === 401) {
      const user = useUserStore()
      user.logout()
      router.push({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
      ElMessage.warning('登录已过期，请重新登录')
    } else if (status === 403) {
      ElMessage.error('没有权限执行此操作')
    } else {
      ElMessage.error('网络异常，请稍后重试')
    }
    return Promise.reject(err)
  }
)

export default request
```

**约定：**

1. 页面组件不直接使用 axios，一律调用 `api/` 模块函数。
2. `code !== 0` 的提示由拦截器统一弹出，组件内不重复提示；错误码语义见整合文档附录 C。
3. 分页返回 `{page, size, total, pages, list}`；表格绑 `list`，分页器绑 `total`。
4. 日期时间字符串为 ISO；展示层统一 `format.js` 转换；径赛成绩统一秒提交，展示层换算 `m'ss"`。
5. 字段以 `docs/api.md` 为准；发现不一致先与后端核对并更新契约，避免前端单方调整字段名。

## 8. 组件复用规划

**分层：** 页面组件（views）→ 业务组件（business）→ 基础组件（base）。

| 组件 | 类型 | 用在哪 | props 要点 |
| --- | --- | --- | --- |
| `BaseTable` / `BasePagination` | base | 全部列表页 | columns + 数据源；`useTable` 组合式驱动 |
| `StatusTag` | base | 报名 / 记录 / 赛程 / 公告 | type（字典分组）+ value；颜色集中维护 |
| `ConfirmButton` | base | 取消 / 驳回 / 删除 / 重算 | 确认文案 + loading |
| `UploadFile` | base | 头像 / 封面 / Excel | accept + maxSize 前置校验 |
| `ImportDialog` | business | P-15 / P-29 | 模板地址 + 提交地址；回执（总数 / 成功 / 失败行） |
| `ScheduleEditor` | business | P-23 | 编排数据 + 冲突提示 |
| `UnitConvertInput` | business | P-25 | 秒值 v-model + 双向换算回显 |
| `QrCodeDialog` | business | P-31 | PNG 地址 + 缓存说明 |
| `RankTable` | business | P-09 / P-26 | 列配置（配速格式化、名次列） |

**组件抽取原则：** 仅单一页面使用且逻辑简单（< 30 行）的功能先在页面内实现，出现第二处复用场景后再行抽取；避免为组件化而组件化。

## 9. UI 与交互规范

- 全中文界面；错误提示明确到字段与行号（导入回执逐行给原因）。
- 破坏性操作（取消报名、驳回、下架、删除、重算、导入覆盖）一律二次确认。
- 空状态统一 `el-empty` + 引导文案；加载态表格 `v-loading`、按钮提交期间 loading 且防重复点击。
- 状态颜色统一由 `StatusTag` 字典维护：成功=绿、待处理=灰/橙、失败/驳回/异常=红，全站一致。
- 数字与时间格式统一 `format.js`；径赛成绩输入统一秒值存储、展示层换算。
- 打印页（P-26 / P-32）使用独立布局与 `print.css`：无导航、表格分页控制、页脚标注生成时间。
- 图表配色克制：单图 ≤ 4 个主色，坐标轴文字浅灰。

## 10. 开发轮次与顺序

| 轮次 | 内容 | 完成标志 |
| :-: | --- | --- |
| 轮 0 | 网页端脚手架（Vite + Router + Pinia + Element Plus + request.js）、`useTable` 与基础组件 | `/api/health` 连通；登录页可登录并按角色跳转 |
| 轮 1 | P-01/P-02/P-06、P-15 学生管理（导入）、P-16 学院专业 | JWT 全链路（过期刷新 / 401 跳转）可用；1 万行导入回执正确 |
| 轮 2 | P-03/P-04/P-05/P-09（赛事报名闭环）、P-11/P-12/P-13 | 学生报名 → 审核复核全链路走通 |
| 轮 3 | P-07/P-08、P-17~P-21（检录成绩 + 长跑） | 签到、成绩、记录审核、异常检测页面可用 |
| 轮 4 | P-22~P-27（运动会）、P-28~P-31（体测） | 编排秩序册、晋级导入、成绩公示、体测二维码闭环 |
| 轮 5 | P-10/P-14 统计看板、P-26/P-32 公示与打印页 | 图表与数据库一致；公示打印页可用 |
| 轮 6 | 打磨：空状态、错误提示、响应式、打印样式、lint 全绿 | M4 / M5 验收清单通过 |

> 前后端依据契约并行开发：接口未就绪的页面先按 `docs/api.md` 字段定义实现 `api/` 层，并以本地模拟数据占位。

## 11. 前端验收清单

**A. 基础运行**
- [ ] `npm run dev` 启动无报错；`npm run build` 成功 0 error；`npm run lint` 无 error
- [ ] 打印页（P-26 / P-32）无导航布局、分页控制正确

**B. 认证与权限**
- [ ] 登录签发 JWT；令牌过期自动 refresh；refresh 失效跳登录并保留 redirect
- [ ] 未登录访问受保护页跳 `/login`；学生访问后台路由被拦；多标签页令牌状态一致
- [ ] 401 / 403 统一提示，不出现白屏

**C. 页面与交互**
- [ ] 32 个页面全部可达且与路由表一致
- [ ] 学生导入：模板下载、1 万行回执（总数 / 成功 / 逐行失败）展示正确
- [ ] 报名表单字段级校验；免责声明未勾选不能提交；提交防连点
- [ ] 赛程编排：自动生成 → 手工调整 → 冲突提示 → 秩序册预览打印
- [ ] 径赛成绩输入双向换算回显正确；公示与获奖打印页无导航、分页正常
- [ ] 长跑记录提交展示"待审核 / 异常"状态与原因；异常列表可处理
- [ ] 体测成绩按项目独立录入；重算后展示更新；二维码弹窗可展示、缓存提示准确
- [ ] 问卷每人一次提交限制生效；统计图表切换维度数据刷新正确

**D. 与契约一致**
- [ ] 所有请求走 `api/` 模块；组件内无裸 axios
- [ ] 字段小驼峰、日期 ISO、成绩单位秒，与 `docs/api.md` 一致

---

*本前端文档与《StartLine-后端文档》配套使用；接口字段冲突时以仓库 `docs/api.md` 为准。*
