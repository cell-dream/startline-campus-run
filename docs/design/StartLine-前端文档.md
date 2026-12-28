# StartLine · 校园体育综合服务平台 — 前端开发文档

> **文档版本**：V4.0（JSP 技术栈）
> **上游依据**：《StartLine-整合文档》第 5/6/9/10 章（功能清单、模块需求说明、页面清单、接口契约）
> **适用对象**：前端负责人；后端对接人：后端负责人
> **仓库**：[cell-dream/startline-campus-run](https://github.com/cell-dream/startline-campus-run) `jsp/` 目录

---

## 1. 前端定位与职责边界

**网页端是 JSP 页面（JSP + JSTL + EL 服务端渲染页面骨架，原生 JS 通过 AJAX 调用 `/api` JSON 接口），与后端打包在同一个 war 内，是本期唯一客户端；登录态为 HttpSession，32 条页面路由由 `PageFilter` 统一转发到 `/WEB-INF/views/**/*.jsp`，响应解析遵循统一格式 `{code, msg, data}`；移动端接入为后续扩展方向。**

| 前端职责 | 边界（由后端承担） |
| --- | --- |
| JSP 页面模板、公共片段（头部菜单 / 提示 / 弹窗容器）、静态资源 | 业务规则的最终裁决（名额、约束、权限由后端判定） |
| 按 `sessionScope.loginUser.role` 用 JSTL 输出菜单与用户信息（页面级权限由 `PageFilter` 302 拦截） | 权限拦截与 401/403 响应（`AuthFilter` 校验 Session / JWT，前端隐藏仅为体验） |
| 表单校验、交互反馈、图表渲染（ECharts）、打印样式 | 并发扣减名额（后端条件更新） |
| 上传前的大小 / 类型预校验（≤2MB；导入文件 .xlsx ≤5MB） | 文件的服务端校验与保存（白名单 + UUID 重命名） |
| 径赛成绩展示层单位换算（m'ss"） | 成绩的数据库口径（秒）与换算工具（后端为准，前端换算仅用于输入回显） |
| 公示页 / 获奖页 / 秩序册的打印样式 | 公示数据的生成与缓存 |

职责划分原则：前端负责交互体验与输入的初步校验，业务正确性以后端返回结果为唯一依据。

## 2. 技术栈与版本

| 依赖 | 版本 | 用途 |
| --- | --- | --- |
| JSP | Jakarta Pages（Tomcat 11 内置 Jasper） | 页面模板，全部放在 `WEB-INF/views`，禁止通过 URL 直接访问 |
| JSTL | 3.0（`jakarta.tags.core`） | `<c:if>` / `<c:choose>` / `<c:forEach>` 等标签，JSP 中不写 Java 脚本片段 |
| EL | Jakarta EL 5 | 读取 `sessionScope.loginUser`、`requestScope.*`（pageTitle / activeMenu / pathId / bootstrapJson） |
| 原生 JavaScript | ES2017+（无框架） | `jsp/static/js`：`api.js`、`common.js`、`slider-captcha.js`、`pages/*.js` |
| ECharts | 5.x（本地 `static/js/vendor/echarts.min.js`） | 统计图表，不使用 CDN |
| CSS | 手写 CSS（CSS 变量 Token） | `theme.css` / `base.css` / `components.css` / `pages/misc.css`；组件类名以 `el-` 为前缀（`.el-button`、`.el-card` 等），样式全部自绘 |
| Servlet / Filter | Servlet 6（Jakarta） | `PageFilter` 页面路由与会话校验；`AuthFilter` JSON 接口鉴权 |
| Tomcat | 11.0.26 | Context Path `/api` |
| Maven | 3.x | `mvn clean package` 产出 `api.war`（含 JSP 与静态资源） |

> 页面全部为服务端 JSP 模板 + 原生 JS，不引入任何前端框架、构建工具或 CDN；所有样式由 `jsp/static/css` 自绘。

## 3. 项目结构与命名规范

### 3.1 网页端完整目录树

```
jsp/
├─ WEB-INF/views/                    # 32 个 .jsp 页面（禁止 URL 直连）
│  ├─ common/                        # 公共片段（pageEncoding UTF-8）
│  │  ├─ head.jspf                   # <meta>、<title>、4 个公共 CSS
│  │  ├─ header.jspf                 # 顶部导航（按 role 输出三套菜单 + 用户信息 + 退出）
│  │  ├─ toast.jspf                  # 全局 toast 容器
│  │  └─ modal.jspf                  # 全局弹窗根节点
│  ├─ auth/
│  │  ├─ login.jsp                   # P-01
│  │  └─ register.jsp                # P-02
│  ├─ event/
│  │  ├─ events.jsp                  # P-03
│  │  ├─ event-detail.jsp            # P-04
│  │  └─ my-registrations.jsp        # P-05
│  ├─ profile/profile.jsp            # P-06
│  ├─ result/results.jsp             # P-09
│  ├─ run/run.jsp                    # P-21
│  ├─ fitness/my-fitness.jsp         # P-31
│  ├─ meet/
│  │  ├─ publish.jsp                 # P-26
│  │  └─ result-print.jsp            # P-32（打印独立布局，无 header）
│  ├─ referee/                       # P-07 / P-08 / P-25 / P-29
│  │  ├─ checkin.jsp
│  │  ├─ results.jsp
│  │  ├─ meet-results.jsp
│  │  └─ fitness-input.jsp
│  └─ admin/
│     ├─ dashboard.jsp               # P-10
│     ├─ event/{events,groups,registrations}.jsp     # P-11 ~ P-13
│     ├─ stats/stats.jsp             # P-14
│     ├─ student/{students,org}.jsp                  # P-15 / P-16
│     ├─ run/{tasks,routes,records,anomalies}.jsp    # P-17 ~ P-20
│     ├─ meet/{items,schedule,advancements,feedback}.jsp  # P-22 ~ P-24 / P-27
│     └─ fitness/{projects,eligibility}.jsp          # P-28 / P-30
└─ static/
   ├─ css/
   │  ├─ theme.css                   # 颜色、字号、间距、圆角等 CSS 变量（全站唯一 token 源）
   │  ├─ base.css                    # 布局与导航（header / 菜单 / 页面容器 / 表格 / 打印）
   │  ├─ components.css              # 按钮、输入框、标签、弹窗、toast、滑块验证码等
   │  └─ pages/misc.css              # 页面级补充样式
   ├─ js/
   │  ├─ api.js                      # fetch 封装（自动附带 Session Cookie）：SL.api.get/post/put/blob + 错误处理
   │  ├─ common.js                   # 公共能力：toast / 弹窗 / 表格 / 分页 / 表单校验 / 字典 / 格式化 / 导入 / 幕布
   │  ├─ slider-captcha.js           # 滑块拼图组件 + RSA-OAEP-256 密码加密
   │  ├─ pages/*.js                  # 32 个页面脚本（与 pageKey / JSP 一一对应）
   │  └─ vendor/echarts.min.js       # ECharts 5（本地副本）
   ├─ img/                           # logo.svg、login-mark.svg、favicon.svg
   ├─ cursors/                       # macOS 风格自定义光标（3 个 PNG）
   └─ favicon.ico / favicon.svg
```

> 移动端（UniApp / 小程序）为后续扩展方向：本期 `api.md` 定义的 JSON 接口与页面路由无关，可被后续移动端复用；`jsp/` 不预留移动端目录。

### 3.2 命名与代码规范

| 对象 | 规范 | 示例 |
| --- | --- | --- |
| JSP 文件 | 小写连字符，按业务域目录；文件名 = `PageRoutes.Route.jsp()` | `admin/event/registrations.jsp` |
| JSP 内 Java 代码 | 禁止 `<%= %>` 脚本片段，只用 JSTL 标签 + EL | `<c:if test="${sessionScope.loginUser.role == 1}">` |
| 公共片段 | `common/*.jspf`，用 `<%@ include file="/WEB-INF/views/common/xxx.jspf" %>` 引入 | `common/header.jspf` |
| 静态资源前缀 | JSP 里 `\${pageContext.request.contextPath}/static/...`；JS 里 `SL.ctx() + '/static/...'` | — |
| 页面脚本 | `static/js/pages/<pageKey>.js`，pageKey 与 `PageRoutes` / `window.STARTLINE.page` 一致 | `pages/admin-registrations.js` |
| 全局对象 | `window.SL`（公共封装命名空间）、`window.STARTLINE`（后端注入的引导数据） | `SL.api.get('/events')` |
| JS 变量 / 函数 | camelCase；常量 UPPER_SNAKE_CASE | `eventId`, `STATUS_COLORS` |
| 静态资源版本号 | 查询串 `?v=YYYYMMDDx` 全站统一同一版本 | `?v=20261228j` |
| 页面路由 | 只改 `backend/.../common/PageRoutes.java`，JSP 中不做路径分支判断 | — |

> 目录原则：JSP 只放 `WEB-INF/views`（禁止 URL 直连），静态资源只放 `static/`；新页面先在 `PageRoutes` 与路由总表登记，再建 JSP / JS / 路由。

## 4. 登录态与全局数据

**登录态放在服务端 HttpSession，页面与接口按会话识别用户。**

1. `POST /api/auth/login` 成功后，后端把用户视图（`id, username, realName, role, ...`）写入 `session.setAttribute("loginUser", …)` 并返回 `Set-Cookie: JSESSIONID; Path=/api; HttpOnly`；同时响应体仍返回 `accessToken / refreshToken`（兼容原有 JWT 接口）。
2. JSP 通过 EL 读取登录用户：`${sessionScope.loginUser.realName}`、`${sessionScope.loginUser.role}`；`header.jspf` 按 `role`（0 学生 / 1 管理员 / 2 裁判）用 `<c:choose>` 输出对应菜单。
3. 页面导航高亮由 `PageFilter` 写入 `request.setAttribute("activeMenu", …)`，JSP 比较后加 `is-active` 类。
4. 每个页面在 `</body>` 前注入一次引导数据（`PageFilter` 写入 `requestScope.bootstrapJson`，已做 `<`、`>`、`&` 的 JSON 转义）：

```html
<script>window.STARTLINE = ${empty requestScope.bootstrapJson ? '{}' : requestScope.bootstrapJson};</script>
```

```json
{
  "ctx": "/api",
  "page": "event-detail",
  "pathId": "6",
  "query": {},
  "user": { "id": 1, "username": "admin", "realName": "管理员", "role": 1, "avatar": null }
}
```

5. JS 中统一用 `SL.ctx()`（返回 `window.STARTLINE.ctx`）拼接口与静态资源路径，禁止写死 `/api` 或 `http://localhost:8080`。
6. **不在 localStorage / sessionStorage 保存任何令牌，不发送 `Authorization` 头，不读 `document.cookie`**（Cookie 为 HttpOnly）。
7. 会话失效（HTTP 401 或 `code = 1002`）时，`api.js` 统一跳转 `${ctx}/login?redirect=<当前路径>`。

## 5. 路由总表（32 个页面）

页面路由由后端 `PageRoutes` 维护，`PageFilter` 按表做会话校验与角色校验，命中后 forward 到对应 JSP；`/` 重定向到 `/login`。

| 页面 | 路由 | JSP 文件 | 访问角色 |
| --- | --- | --- | --- |
| P-01 登录页 | `/login` | `auth/login.jsp` | 公开（已登录访问 → 302 角色首页） |
| P-02 注册页 | `/register` | `auth/register.jsp` | 公开 |
| P-03 赛事列表页 | `/events` | `event/events.jsp` | 已登录 |
| P-04 赛事详情与报名页 | `/events/:id` | `event/event-detail.jsp` | 已登录 |
| P-05 我的报名页 | `/my/registrations` | `event/my-registrations.jsp` | 学生（0） |
| P-06 个人中心页 | `/profile` | `profile/profile.jsp` | 已登录 |
| P-07 检录签到页 | `/referee/checkin` | `referee/checkin.jsp` | 管理员（1）/ 裁判（2） |
| P-08 成绩录入页 | `/referee/results` | `referee/results.jsp` | 管理员 / 裁判 |
| P-09 成绩查询页 | `/results` | `result/results.jsp` | 已登录 |
| P-10 后台看板 | `/admin/dashboard` | `admin/dashboard.jsp` | 管理员 |
| P-11 赛事管理页 | `/admin/events` | `admin/event/events.jsp` | 管理员 |
| P-12 组别管理页 | `/admin/events/:id/groups` | `admin/event/groups.jsp` | 管理员 |
| P-13 报名审核页 | `/admin/registrations` | `admin/event/registrations.jsp` | 管理员 |
| P-14 统计图表页 | `/admin/stats` | `admin/stats/stats.jsp` | 管理员 |
| P-15 学生信息管理页 | `/admin/students` | `admin/student/students.jsp` | 管理员 |
| P-16 学院专业管理页 | `/admin/org` | `admin/student/org.jsp` | 管理员 |
| P-17 跑步任务配置页 | `/admin/run/tasks` | `admin/run/tasks.jsp` | 管理员 |
| P-18 打卡点与路线管理页 | `/admin/run/routes` | `admin/run/routes.jsp` | 管理员 |
| P-19 跑步记录审核页 | `/admin/run/records` | `admin/run/records.jsp` | 管理员 |
| P-20 异常记录检测页 | `/admin/run/anomalies` | `admin/run/anomalies.jsp` | 管理员 |
| P-21 长跑记录页（学生） | `/run` | `run/run.jsp` | 学生 |
| P-22 运动会项目管理页 | `/admin/meet/items` | `admin/meet/items.jsp` | 管理员 |
| P-23 赛程编排页 | `/admin/meet/schedule` | `admin/meet/schedule.jsp` | 管理员 |
| P-24 晋级名单管理页 | `/admin/meet/advancements` | `admin/meet/advancements.jsp` | 管理员 |
| P-25 运动会成绩录入页 | `/referee/meet/results` | `referee/meet-results.jsp` | 管理员 / 裁判 |
| P-26 成绩公示与获奖公示页 | `/meet/publish` | `meet/publish.jsp` | 管理员 |
| P-27 反馈信息页 | `/admin/meet/feedback` | `admin/meet/feedback.jsp` | 管理员 |
| P-28 体测项目管理页 | `/admin/fitness/projects` | `admin/fitness/projects.jsp` | 管理员 |
| P-29 体测成绩录入页 | `/referee/fitness/input` | `referee/fitness-input.jsp` | 管理员 / 裁判 |
| P-30 补测资格审核页 | `/admin/fitness/eligibility` | `admin/fitness/eligibility.jsp` | 管理员 |
| P-31 我的体测成绩页 | `/my/fitness` | `fitness/my-fitness.jsp` | 学生 |
| P-32 成绩榜打印样式页 | `/meet/publish/print` | `meet/result-print.jsp` | 管理员（打印独立布局，无导航） |

**`PageFilter` 规则（与上表一致）：**

1. 页面请求判定：`GET` / `HEAD`，`Accept` 含 `text/html`，且路径命中 `PageRoutes` 路由表（其余请求原样放行给 JSON 接口，由 `AuthFilter` 处理）。
2. 未登录访问受保护页面 → 302 `{ctx}/login?redirect=<原路径及查询串>`。
3. 已登录访问 `/login` → 302 到角色首页（学生 `/events`；管理员 `/admin/dashboard`；裁判 `/referee/checkin`）。
4. 已登录但角色不符 → 302 到本角色首页，不渲染页面。
5. 动态段通过 request 属性注入：`/events/:id` → `${requestScope.pathId}`（同时也出现在 `STARTLINE.pathId`）；页面查询参数原样保留（如 `/admin/registrations?eventId=2&status=0`，JS 读 `STARTLINE.query`）。
6. 页面 URL 支持刷新、直达、前进后退和收藏。

## 6. 页面实现说明

> 每页说明核心元素、关键交互、调用接口与实现注意事项；页面结构在 JSP 中，交互与请求在对应的 `static/js/pages/<pageKey>.js` 中。

**基础页约定（P-01 ~ P-14）：**

1. 登录：点「登录」先校验账号密码，再弹出「安全验证」弹窗加载滑块验证码；验证码请求带时间戳防缓存；拖动确认后先 `GET /auth/public-key` 取公钥、`SL.encryptPassword` 加密密码，再 `POST /auth/login`；失败文案沿用后端 `msg` 并自动换一张验证码；成功后按 `redirect` 或角色首页跳转。
2. 注册 / 个人中心：校验提示到具体字段；学号只读；头像上传前置校验 jpg/png ≤ 2MB。
3. 赛事列表 / 详情：分页参数与 `{page, size, total, pages, list}` 一致；剩余名额由接口直接返回，前端不重复计算；约束不满足的组别禁用并标注原因（后端仍二次校验）。
4. 我的报名 / 审核：`SL.statusTag(type, value)` 映射字典；取消与驳回二次确认（`SL.confirm`）；审核通过后展示复核结果列；"该报名已处理"提示后自动刷新。
5. 检录签到：输入框自动清空聚焦；四类异常提示与后端一致；名单每次核销后刷新。
6. 路跑成绩录入：时间输入换算为**秒**提交；完赛必填芯片成绩；列表分页用 `SL.renderPagination`。
7. 成绩查询：配速显示 `m'ss"`；榜单只显示完赛选手；空数据占位。
8. 统计图表：口径以后端返回为准，切换维度复用同一 ECharts 实例 `setOption`。

**新增页要点：**

| 页面 | 要点与注意事项 | 主要接口 |
| --- | --- | --- |
| P-15 学生信息管理 | 公共导入弹窗 `SL.openImportDialog`：先下载模板 → 上传 .xlsx → 展示回执（总数 / 成功 / 逐行失败原因）；筛选学院 → 专业 → 班级三级联动；启用 / 禁用二次确认 | students 系列 |
| P-16 学院专业管理 | 两级联动表；已产生业务数据的学院 / 专业仅可停用（后端拒绝删除时展示原因） | colleges / majors |
| P-17 跑步任务配置 | 表单：有效日期区间、要求次数、单次里程下限 / 上限、配速阈值；保存后启停用 | run/tasks |
| P-18 打卡点与路线管理 | 路线下打卡点有序列表（上移下移排序）；经纬度输入校验；打卡点被记录引用时禁止删除 | run/routes, checkpoints |
| P-19 跑步记录审核 | 明细抽屉展示里程 / 时长 / 配速 / 打卡序列；通过 / 驳回（填原因）；批量驳回逐条提交 | run/records 审核 |
| P-20 异常记录检测 | 列表按异常类型筛选；展示检测命中的具体规则与数据；"判定无效 / 恢复待审核"二次确认 | run/anomalies |
| P-21 长跑记录（学生） | 顶部任务进度卡（已完成 / 要求次数）；提交表单选择路线 → 自动带出打卡点清单勾选；提交后展示"待审核 / 异常"状态与原因 | run/records |
| P-22 运动会项目管理 | 项目类型（径赛 / 田赛）切换不同表单（距离 / 器材）；晋级规则（前 N 名 + 最好成绩补足）录入 | meet/items |
| P-23 赛程编排 | "自动编排"按钮调用生成接口后进入可编辑表格；手工调整时间 / 组次 / 道次；保存时后端冲突校验失败需展示冲突项；"生成秩序册"跳预览（可打印） | meet/schedule, orderbook |
| P-24 晋级名单管理 | "按规则生成"（topN + 最好成绩）→ 预览 → 确认；Excel 导入覆盖前二次确认；导入留痕展示 | meet/advancements |
| P-25 运动会成绩录入 | 成绩输入框支持秒或 m'ss" 双向换算实时回显；提交统一秒（0.01 精度）；返回名次与破纪录标记展示 | referee/meet/results, units/convert |
| P-26 / P-32 公示与打印 | 公示单 / 获奖名单（前 3 / 前 8）表格化展示；打印页使用独立布局（`result-print.jsp` 不引 header，`base.css` 的 `@media print` 隐藏导航并控制分页） | meet/results, awards |
| P-27 反馈信息 | 列表按状态筛选；回复后状态流转为"已回复" | meet/feedback |
| P-28 体测项目管理 | 项目 + 评分标准两块：标准按性别分行、阈值区间录入；"重算"按钮触发全量重算（需确认） | fitness/projects, standards, recalculate |
| P-29 体测成绩录入 | 按项目独立录入界面（解耦）；单条录入（学号 + 原始值）即时返回得分与等级；批量导入复用 `SL.openImportDialog` | fitness/records |
| P-30 补测资格审核 | 不合格名单自动生成；审核通过 / 不通过填意见；补测成绩录入后重算 | fitness/eligibility |
| P-31 我的体测成绩 | 项目卡片式展示（原始值 / 得分 / 等级）+ 总分；二维码弹窗展示服务端 PNG；提示缓存与核验规则 | fitness/my, qr |

## 7. API 调用约定（api.js）

```js
// jsp/static/js/api.js（节选）
SL.ctx = function () {
  return (window.STARTLINE && window.STARTLINE.ctx) || '';
};

async function apiFetch(path, options) {
  const opts = Object.assign({ credentials: 'same-origin' }, options || {});
  // body 非 FormData 时自动 JSON.stringify 并加 Content-Type
  const res = await fetch(SL.ctx() + path, opts);
  // 401 / code 1002 → SL.redirectLogin()；403 / code 1003 → toast 权限不足
  // 其他 code≠0 → toast msg；code=0 → 返回 json.data
}

SL.api = {
  get(path, params),               // 自动拼 query（跳过 undefined/null/''）
  post(path, body),
  put(path, body),
  blob(path, params),               // responseType: 'blob'，返回 { data, headers, response }
  saveBlob(response, fallbackName)  // 解析 Content-Disposition，<a download> 触发下载
};
window.apiFetch = apiFetch;
```

**约定：**

1. 页面脚本不直接写 `fetch`，一律调用 `SL.api.*`；路径统一以 `SL.ctx()` 为前缀，写相对 ctx 的路径（如 `/events`、`/admin/registrations`），禁止写死 `/api/...` 或 `http://localhost:5173`。
2. 请求自动带 `credentials: 'same-origin'`（Session Cookie）；**不设置 `Authorization` 头**。
3. 统一响应 `{code, msg, data}`：`code === 0` 时 `SL.api.*` 直接 resolve `data`；失败按 `code` 统一 toast（1002 → 跳登录；1003 → 权限不足；其余提示 `msg`），调用方不重复弹提示。
4. 文件上传用 `FormData` 作为 body，**不要手动设置 `Content-Type`**；文件下载 / 导出用 `SL.api.blob(...)` + `SL.api.saveBlob(resp, '默认文件名')`（文件名优先取 `Content-Disposition`）。
5. 分页返回 `{page, size, total, pages, list}`；列表数据兼容用 `SL.toList(data)`；输出到 HTML 的字符串一律 `SL.esc()` 转义。
6. 字段以 `docs/api.md` 为准；发现不一致先与后端核对并更新契约，避免前端单方调整字段名。

## 8. 公共封装与复用（common.js / slider-captcha.js）

| 能力 | API（`window.SL`） | 说明 |
| --- | --- | --- |
| HTTP | `SL.api.get / post / put / blob / saveBlob`，`SL.ctx()` | `api.js`，见第 7 节 |
| 提示 | `SL.toast(msg, type)` | `success / warning / error / info`，容器见 `common/toast.jspf` |
| 弹窗 / 抽屉 / 确认 | `SL.openDialog(opts)`、`SL.openDrawer(opts)`、`SL.confirm(msg, opts)`、`SL.confirmAction(msg, action)` | `common/modal.jspf` 为弹窗根节点 |
| 表格 / 分页 / 列表 | `SL.renderTable(container, opts)`、`SL.renderPagination(container, opts)`、`SL.createList(opts)` | 列表页统一分页与 loading |
| 表单 | `SL.bindForm(root, rules, onSubmit)`、`SL.fieldValue(root, name)`、`SL.readForm(root, names)` | 字段级校验提示 |
| 导入 | `SL.openImportDialog(opts)` | 模板下载 + 上传 + 回执（总数 / 成功 / 失败行） |
| 字典 / 标签 | `SL.statusMeta / statusLabel / statusOptions / statusTag(type, value)` | 状态字典集中维护 |
| 格式化 | `SL.formatDateTime`、`SL.formatPace`、`SL.formatRaceTime`、`SL.parseRaceTime`、`SL.formatDuration`、`SL.formatTerm` | 时间 / 配速 / 径赛时间换算 |
| 校验 | `SL.isPhone`、`SL.isStudentNo`、`SL.isLongitude`、`SL.isLatitude` | 表单规则 |
| 加载态 | `SL.setLoading(el, bool)` | 页面 / 按钮 loading |
| 滑块验证码 | `SL.SliderCaptcha(container, { onConfirm, onRefresh })` | `slider-captcha.js` |
| 密码加密 | `SL.encryptPassword(plain, publicKeyBase64)` | WebCrypto RSA-OAEP-256 |
| 开场幕布 | `SL.playIntro()` | `data-intro="1"` 的页面在登录后播放一次 |

**复用原则：** 公共逻辑放 `common.js` 并只暴露 `SL.*` 一个命名空间；仅单页使用的逻辑放对应 `pages/*.js`；页面脚本只读写自己的 DOM（`id` 前缀化），避免互相依赖。

## 9. UI 与交互规范

- 全中文界面；错误提示明确到字段与行号（导入回执逐行给原因）。
- 破坏性操作（取消报名、驳回、下架、删除、重算、导入覆盖）一律二次确认。
- 空状态统一使用 `.el-empty` 空状态块 + 引导文案；列表 loading 用 `SL.setLoading`；按钮提交期间 loading 且防重复点击。
- 状态颜色统一由 `SL.statusTag` 字典维护：成功=绿、待处理=灰/橙、失败/驳回/异常=红，全站一致。
- 数字与时间格式统一由 `SL.format*` 处理；径赛成绩输入统一秒值存储、展示层换算 `m'ss"`。
- 打印页（P-26 / P-32）使用独立布局（`result-print.jsp` 不引 header），`@media print` 隐藏导航、控制分页、页脚标注生成时间。
- 图表配色克制：单图 ≤ 4 个主色，坐标轴文字浅灰。
- 视觉基线：以界面原型（`docs/prototype`）为准，布局 / 配色 / 字号 / 间距 / 文案 / 图标全站统一；样式调整须通过 `theme.css` 的 CSS 变量统一修改。

## 10. 开发轮次与顺序

| 轮次 | 内容 | 完成标志 |
| :-: | --- | --- |
| 轮 0 | JSP 骨架：`PageRoutes` / `PageFilter` 路由、`common/*.jspf` 公共片段、`api.js` / `common.js`、`theme.css` ~ `components.css` | `/api/login` 可打开并登录，登录后按角色跳转 |
| 轮 1 | P-01 / P-02 / P-06、P-15 学生管理（导入）、P-16 学院专业 | 会话全链路（未登录 302 / 401 跳登录）可用；1 万行导入回执正确 |
| 轮 2 | P-03 / P-04 / P-05 / P-09（赛事报名闭环）、P-11 / P-12 / P-13 | 学生报名 → 审核复核全链路走通 |
| 轮 3 | P-07 / P-08、P-17 ~ P-21（检录成绩 + 长跑） | 签到、成绩、记录审核、异常检测页面可用 |
| 轮 4 | P-22 ~ P-27（运动会）、P-28 ~ P-31（体测） | 编排秩序册、晋级导入、成绩公示、体测二维码闭环 |
| 轮 5 | P-10 / P-14 统计看板、P-26 / P-32 公示与打印页 | 图表与数据库一致；公示打印页可用 |
| 轮 6 | 打磨：空状态、错误提示、响应式、打印样式、无 console 报错 | M4 / M5 验收清单通过 |

> 前后端依据契约并行开发：接口未就绪的页面先按 `docs/api.md` 字段定义实现调用，缺失接口在页面 toast 中提示，不写死假数据。

## 11. 前端验收清单

**A. 基础运行**
- [ ] `cd backend && mvn clean package` 成功，`target/api.war` 内含 32 个 `.jsp`、`common/*.jspf` 与 `static/` 资源
- [ ] Tomcat 部署后 `/api/login` 可打开；`/api/` 重定向 `/api/login`；页面引用的静态资源全部 200
- [ ] `jsp/` 内无第三方前端框架、CDN 引用与 `iframe`；无控制台报错、无中文乱码
- [ ] 打印页（P-26 / P-32）无导航布局、分页控制正确

**B. 认证与权限**
- [ ] 登录成功写入 HttpSession（`loginUser`），`JSESSIONID` 为 HttpOnly；退出后会话失效
- [ ] 未登录访问受保护页 302 到 `/login?redirect=…`；已登录访问 `/login` 302 到角色首页
- [ ] 学生 / 裁判 / 管理员看到的菜单与可访问页面与第 5 节一致；越权访问 302 回本角色首页
- [ ] 接口 401 / 403 统一处理（跳登录 / toast 权限不足），不出现白屏

**C. 页面与交互**
- [ ] 32 个页面全部可达且与路由表一致（刷新、直达、前进后退正常）
- [ ] 学生导入：模板下载、1 万行回执（总数 / 成功 / 逐行失败）展示正确
- [ ] 报名表单字段级校验；免责声明未勾选不能提交；提交防连点
- [ ] 赛程编排：自动生成 → 手工调整 → 冲突提示 → 秩序册预览打印
- [ ] 径赛成绩输入双向换算回显正确；公示与获奖打印页无导航、分页正常
- [ ] 长跑记录提交展示"待审核 / 异常"状态与原因；异常列表可处理
- [ ] 体测成绩按项目独立录入；重算后展示更新；二维码弹窗可展示、缓存提示准确
- [ ] 问卷每人一次提交限制生效；统计图表切换维度数据刷新正确

**D. 与契约一致**
- [ ] 所有请求走 `SL.api.*`，路径以 `SL.ctx()` 为前缀，无裸 `fetch`、无 `Authorization` 头、无令牌存储
- [ ] 字段小驼峰、日期 ISO、成绩单位秒，与 `docs/api.md` 一致

---

*本前端文档与《StartLine-后端文档》配套使用；接口字段冲突时以仓库 `docs/api.md` 为准。*
