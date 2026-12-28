# StartLine Vue → JSP 改造接口契约（v1.0）

> 适用项目：StartLine 校园体育综合服务平台（组号 05）
> 改造目标：前端由 Vue 3 SPA 改为 Tomcat 11 + JSP 页面，页面结构、文案、配色、布局、交互保持不变。
> 配套提示词：`StartLine-Vue转JSP-前端AIAgent提示词.md`

---

## 1. 架构结论

采用**混合模式**，不做纯前后端分离，也不要求所有列表都改成 JSTL 服务端渲染：

- **JSP 服务端渲染**：页面骨架、公共头部/菜单、当前登录用户、角色菜单权限、首屏空状态/标题、表单初始结构。
- **JSTL/EL**：公共片段、登录用户信息、角色判断、循环渲染固定选项和首屏简单数据。
- **原生 JS + 同源 AJAX**：表格分页/筛选、弹窗表单、滑块验证码、图表、文件上传、导出等动态交互，继续调用现有 JSON 接口。
- **不引入**：Vue、React、Vite、Element Plus Vue 运行时、npm 构建产物、CDN 资源。
- **页面 URL 不变**：现有 `/login`、`/events`、`/admin/dashboard` 等 32 条路由路径保持原样，只把实现从 `.vue` 换成 `.jsp`。

## 2. 后端需要改什么

后端**要改入口层和鉴权**，但不需要重写 DAO/Service/SQL 业务逻辑：

1. 新增 `PageServlet`（或按模块拆 PageController）：
   - 映射所有页面路由到 `/WEB-INF/views/**/*.jsp`；
   - 设置 `pageKey`、`activeMenu`、`pathId`、`query`、`bootstrapJson` 等 request 属性；
   - 未登录访问受保护页面 → 302 到 `{ctx}/login?redirect=...`；
   - 已登录但角色不符 → 按角色重定向到各自首页；
   - 页面路由不经过 JSON 返回。
2. 登录态改为 `HttpSession`：
   - `POST {ctx}/auth/login` 成功后写入 `session.setAttribute("loginUser", user)` 并返回 `Set-Cookie: JSESSIONID=...; Path={ctx}; HttpOnly; SameSite=Lax`；
   - `GET {ctx}/auth/me` 从 Session 读取当前用户；
   - `POST {ctx}/auth/logout` 使 Session 失效；
   - 旧的 JWT 登录响应字段保留，用于兼容原接口；JSP 前端不再保存/发送 `Authorization`。
3. `AuthFilter` 调整：
   - 放行 `/static/**`、登录页、注册页、公开接口；
   - 页面请求按 Session 校验登录与角色；
   - JSON 接口同时接受 Session 和原有 `Authorization: Bearer`（JWT 兼容）；
   - 权限规则保持不变：`/admin/**` 管理员；`/referee/**` 管理员/裁判；学生端接口按原规则。
4. 打包与部署：
   - JSP 放入 `backend/src/main/webapp/WEB-INF/views/`，静态资源放入 `backend/src/main/webapp/static/`，一起打进 `api.war`；
   - 去掉对 Vite 5173 的硬依赖；`web.xml` 欢迎页指向 `/login` 路由或首页 Servlet；
   - JSTL 3.0 依赖已在 `pom.xml` 中，无需新增。
5. 统一异常与 401/403：页面请求走重定向；JSON 请求继续返回统一 JSON 错误码。

业务接口的路径、请求参数、响应字段和错误码以仓库 `docs/api.md` 为准，本契约只定义**页面路由、会话鉴权、路径前缀和 JSP 端调用规范**。

## 3. 路径前缀约定

定义 `${ctx}` 为 Web 应用上下文路径：

- WAR 部署为 `ROOT.war` 时：`ctx = ""`
- WAR 部署为 `api.war` 时：`ctx = "/api"`

JSP 中统一写成：

```jsp
${pageContext.request.contextPath}
```

JS 中统一使用后端注入的：

```js
window.STARTLINE.ctx
```

禁止：

- 写死 `http://localhost:5173`
- 写死 `/api/...`（除非当前部署时 `ctx` 本身就是 `/api`）
- 使用 Vite 代理路径或 `import.meta.env`

`docs/api.md` 里的 `/api/xxx` 在 JSP 同源部署下统一理解为 `${ctx}/xxx`。

## 4. 页面路由契约

后端 PageServlet 按下表转发；JSP 文件全部位于 `jsp/WEB-INF/views/`（合并后为 `backend/src/main/webapp/WEB-INF/views/`）。

| 页面 URL（相对 ctx） | JSP 文件 | 可访问角色 |
| --- | --- | --- |
| `/login` | `auth/login.jsp` | 公开 |
| `/register` | `auth/register.jsp` | 公开 |
| `/events` | `event/events.jsp` | 已登录 |
| `/events/:id` | `event/event-detail.jsp` | 已登录 |
| `/my/registrations` | `event/my-registrations.jsp` | 学生 0 |
| `/profile` | `profile/profile.jsp` | 已登录 |
| `/referee/checkin` | `referee/checkin.jsp` | 管理员 1、裁判 2 |
| `/referee/results` | `referee/results.jsp` | 管理员 1、裁判 2 |
| `/results` | `result/results.jsp` | 已登录 |
| `/admin/dashboard` | `admin/dashboard.jsp` | 管理员 1 |
| `/admin/events` | `admin/event/events.jsp` | 管理员 1 |
| `/admin/events/:id/groups` | `admin/event/groups.jsp` | 管理员 1 |
| `/admin/registrations` | `admin/event/registrations.jsp` | 管理员 1 |
| `/admin/stats` | `admin/stats/stats.jsp` | 管理员 1 |
| `/admin/students` | `admin/student/students.jsp` | 管理员 1 |
| `/admin/org` | `admin/student/org.jsp` | 管理员 1 |
| `/admin/run/tasks` | `admin/run/tasks.jsp` | 管理员 1 |
| `/admin/run/routes` | `admin/run/routes.jsp` | 管理员 1 |
| `/admin/run/records` | `admin/run/records.jsp` | 管理员 1 |
| `/admin/run/anomalies` | `admin/run/anomalies.jsp` | 管理员 1 |
| `/run` | `run/run.jsp` | 学生 0 |
| `/admin/meet/items` | `admin/meet/items.jsp` | 管理员 1 |
| `/admin/meet/schedule` | `admin/meet/schedule.jsp` | 管理员 1 |
| `/admin/meet/advancements` | `admin/meet/advancements.jsp` | 管理员 1 |
| `/referee/meet/results` | `referee/meet-results.jsp` | 管理员 1、裁判 2 |
| `/meet/publish` | `meet/publish.jsp` | 管理员 1 |
| `/admin/meet/feedback` | `admin/meet/feedback.jsp` | 管理员 1 |
| `/admin/fitness/projects` | `admin/fitness/projects.jsp` | 管理员 1 |
| `/referee/fitness/input` | `referee/fitness-input.jsp` | 管理员 1、裁判 2 |
| `/admin/fitness/eligibility` | `admin/fitness/eligibility.jsp` | 管理员 1 |
| `/my/fitness` | `fitness/my-fitness.jsp` | 学生 0 |
| `/meet/publish/print` | `meet/result-print.jsp` | 管理员 1，打印布局 |

补充规则：

- `/` 重定向到 `/login`。
- 动态参数通过 request attribute 注入：`/events/:id` 的 `${requestScope.pathId}`；JSP 不直接解析 URL。
- 页面查询参数保持原样，如 `/events/6?from=list`、`/admin/registrations?eventId=2&status=0`。
- 页面 URL 必须支持刷新、直达、前进后退和收藏。

## 5. 页面注入数据（Bootstrap）

每个 JSP 的 `<head>` 或 `<body>` 末尾由后端注入一次（Jackson 序列化，已做安全转义）：

```html
<script>
window.STARTLINE = ${requestScope.bootstrapJson};
</script>
```

`bootstrapJson` 结构：

```json
{
  "ctx": "/api",
  "page": "event-detail",
  "pathId": "6",
  "query": {},
  "user": {
    "id": 1,
    "username": "admin",
    "realName": "管理员",
    "role": 1,
    "studentNo": null,
    "collegeId": null,
    "majorId": null,
    "avatar": null
  }
}
```

- 未登录页面的 `user` 为 `null`。
- 公共 JSP 片段可以直接用 EL：`${sessionScope.loginUser.realName}`、`${sessionScope.loginUser.role}`。
- 角色常量：`0` 学生、`1` 管理员、`2` 裁判/检录员。
- 前端不要自己解析 `document.cookie`，会话 Cookie 为 `HttpOnly`。

## 6. 登录与会话契约

### 6.1 页面与接口

| 项目 | 地址 | 说明 |
| --- | --- | --- |
| 登录页 | `GET {ctx}/login` | 已登录用户访问时重定向到角色首页 |
| 注册页 | `GET {ctx}/register` | 公开 |
| 公钥 | `GET {ctx}/auth/public-key` | 返回 `data.publicKey`，RSA-OAEP-256 |
| 滑块验证码 | `GET {ctx}/auth/captcha` | 返回 `captchaKey, bgImage, pieceImage, bgWidth, bgHeight, pieceSize, pieceY` |
| 登录 | `POST {ctx}/auth/login` | 请求体见下；成功后服务端创建 Session |
| 当前用户 | `GET {ctx}/auth/me` | 从 Session 读取当前用户；未登录返回 401/1001 |
| 退出 | `POST {ctx}/auth/logout` | 使 Session 失效，响应 `code=0` |
| 注册 | `POST {ctx}/auth/register` | 字段与原契约一致，密码 RSA-OAEP-256 加密 |

### 6.2 登录请求体

```json
{
  "username": "admin 或学号",
  "encryptedPassword": "RSA-OAEP-256(Base64)",
  "captchaKey": "验证码 key",
  "captchaX": 123
}
```

- 密码用 WebCrypto 按原逻辑加密；滑块 `captchaX` 为拼图块左边缘逻辑横坐标，允许后端 ±5px 误差。
- 请求必须带 `credentials: 'same-origin'`。
- 登录成功后**不把 `accessToken`/`refreshToken` 写入 localStorage/sessionStorage**；直接按角色跳转：
  - `role = 0` → `${ctx}/events`
  - `role = 1` → `${ctx}/admin/dashboard`
  - `role = 2` → `${ctx}/referee/checkin`
- 登录失败仍使用原错误码和原错误提示位置（滑块失效刷新验证码、账号密码错误 toast）。

### 6.3 AJAX 公共请求封装

JSP 端统一封装一个 `apiFetch(path, options)`：

```js
async function apiFetch(path, options = {}) {
  const res = await fetch(STARTLINE.ctx + path, {
    credentials: 'same-origin',
    headers: {
      'Accept': 'application/json',
      ...(options.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
      ...(options.headers || {})
    },
    ...options
  });
  // 401 / code === 1001：location.href = STARTLINE.ctx + '/login'
  // 403 / code === 1003：按原页面 toast 提示“权限不足”
  // code !== 0：按原页面逻辑提示 msg
  return res.json();
}
```

注意：`options.body` 为 `FormData` 时不能手动设置 `Content-Type`。

## 7. JSON 接口契约（保持不变的部分）

### 7.1 统一响应

```json
{ "code": 0, "msg": "ok", "data": {} }
```

- 分页结构：`{ page, size, total, pages, list }`
- 错误码沿用：`0` 成功、`1001` 未登录/登录失效、`1002` 参数错误、`1003` 权限不足、`2001` 业务冲突、`2002` 重复/状态非法、`2003` 资源不存在、`3001` 上传失败、`5000` 系统异常。
- 业务接口完整清单、字段和请求样例以 `docs/api.md` 为准；前端 AI 可同时对照旧 `frontend/src/api/*.js` 逐个迁移请求，**不能修改字段名、错误码和请求路径语义**。

### 7.2 接口分组（调用路径均为 `${ctx}` 前缀）

| 模块 | 主要接口（相对 ctx） |
| --- | --- |
| 认证 | `/auth/public-key`、`/auth/captcha`、`/auth/login`、`/auth/register`、`/auth/refresh`、`/auth/logout`、`/auth/me`、`/auth/password`、`/auth/avatar` |
| 赛事/组别 | `/events`、`/events/{id}`、`/admin/events/save`、`/admin/events/status`、`/admin/groups`、`/admin/groups/save`、`/admin/groups/delete` |
| 报名/审核 | `/registrations`、`/registrations/my`、`/registrations/{id}`、`/registrations/{id}/cancel`、`/admin/registrations`、`/admin/registrations/{id}`、`/admin/registrations/{id}/review`、`/admin/registrations/recheck`、`/status-logs` |
| 检录/成绩 | `/referee/checkin`、`/referee/checkins`、`/referee/results`、`/results`、`/results/my`、`/results/export` |
| 学生/组织 | `/admin/students`、`/admin/students/save`、`/admin/students/status`、`/admin/students/import`、`/admin/students/import/template`、`/admin/colleges`、`/admin/colleges/save`、`/admin/majors`、`/admin/majors/save`、`/org/colleges`、`/org/majors` |
| 统计 | `/admin/stats/overview`、`/admin/stats?type=registration|checkin|registrationStatus|run|fitness|survey&eventId=` |
| 运动会 | `/admin/meet/items`、`/admin/meet/items/save`、`/admin/meet/items/delete`、`/admin/meet/schedule`、`/admin/meet/schedule/generate`、`/admin/meet/schedule/save`、`/admin/meet/orderbook`、`/meet/units/convert`、`/admin/meet/advancements`、`/admin/meet/advancements/generate`、`/admin/meet/advancements/import`、`/referee/meet/results`、`/meet/results`、`/meet/results/awards`、`/meet/results/my`、`/meet/feedback`、`/admin/meet/feedback/{id}/reply` |
| 阳光长跑 | `/run/tasks`、`/run/routes`、`/run/records`、`/run/records/my`、`/admin/run/tasks`、`/admin/run/tasks/save`、`/admin/run/tasks/status`、`/admin/run/routes`、`/admin/run/routes/save`、`/admin/run/checkpoints/save`、`/admin/run/records`、`/admin/run/records/{id}/review`、`/admin/run/anomalies`、`/admin/run/anomalies/{id}/handle` |
| 体测 | `/admin/fitness/projects`、`/admin/fitness/projects/save`、`/admin/fitness/standards`、`/admin/fitness/standards/save`、`/admin/fitness/records`、`/admin/fitness/records/import`、`/admin/fitness/records/recalculate`、`/admin/fitness/eligibility`、`/admin/fitness/eligibility/review`、`/fitness/my`、`/fitness/qr` |
| 内容 | `/notices`、`/admin/notices/save`、`/admin/notices/status`、`/surveys`、`/surveys/{id}`、`/surveys/{id}/answers`、`/admin/surveys`、`/admin/surveys/{id}/stats` |

### 7.3 特殊请求

- 文件上传（`/auth/avatar`、`/admin/students/import`、`/admin/meet/advancements/import`、`/admin/fitness/records/import`）：`FormData`，不手写 `Content-Type`。
- 文件下载/导出（`/results/export`、`/admin/students/import/template`、`/fitness/qr`）：`fetch` 后取 `res.blob()`，用临时 `<a download>` 触发下载，文件名沿用原接口逻辑或响应头 `Content-Disposition`。
- 运动会成绩录入接口返回字段保持：`{ converted, rank, recordBroken }`；页面结果提示文案沿用原 Vue 页面。
- 统计图接口保持 `{ type, categories, values }`；环形图数据用 `type=registrationStatus`。

## 8. 静态资源与目录约定

```
jsp/
├── WEB-INF/
│   └── views/
│       ├── common/head.jspf
│       ├── common/header.jspf
│       ├── common/sidebar.jspf
│       ├── common/toast.jspf
│       ├── common/modal.jspf
│       ├── auth/login.jsp
│       ├── auth/register.jsp
│       ├── event/...
│       ├── profile/profile.jsp
│       ├── referee/...
│       ├── result/results.jsp
│       ├── admin/...
│       ├── run/...
│       ├── meet/...
│       └── fitness/...
└── static/
    ├── css/theme.css
    ├── css/base.css
    ├── css/components.css
    ├── css/pages/*.css
    ├── js/api.js
    ├── js/common.js
    ├── js/pages/*.js
    ├── js/vendor/echarts.min.js
    ├── img/...
    └── favicon.ico
```

- JSP 只允许放在 `WEB-INF/views`，禁止直接通过 URL 访问 `.jsp`。
- 所有静态资源路径必须用 `${pageContext.request.contextPath}/static/...`，JS 中拼接 `STARTLINE.ctx + '/static/...'`。
- 不使用 CDN；ECharts 从本地 `frontend/node_modules/echarts/dist/echarts.min.js` 复制到 `static/js/vendor/echarts.min.js`。
- 不引入 Vue/Element Plus 运行时；可以保留 ECharts 作为图表库。

## 9. 错误与权限表现

| 情况 | 后端行为 | JSP 页面表现 |
| --- | --- | --- |
| 未登录访问受保护页面 | 302 `{ctx}/login?redirect=原路径` | 显示登录页 |
| 未登录 AJAX | HTTP 401 或 `code=1001` | 跳转 `${ctx}/login` |
| 角色不符访问页面 | 302 到本角色首页 | 不显示无权限菜单入口 |
| 角色不符 AJAX | HTTP 403 或 `code=1003` | 与原页面一致 toast“权限不足” |
| 参数/业务错误 | 对应错误码 | 原表单字段下提示或 toast `msg` |
| 系统异常 | 5000 | 原页面错误提示，不暴露堆栈 |

## 10. 验收清单

- [ ] 页面全部为 `.jsp`，HTML 源码由服务端输出，没有 Vue 挂载点 `#app` 接管整页。
- [ ] war 中不存在 vue 运行时、Element Plus JS、Vite 产物依赖。
- [ ] 32 条页面 URL 均可直达、刷新、前进后退。
- [ ] 三个角色登录后菜单、可访问页面、首页跳转与原 Vue 版一致。
- [ ] 1440×900 与 1280×800 下核心页面与原 Vue 版截图对比，布局/配色/间距/文案/图标无明显差异。
- [ ] 核心链路可用：登录 → 赛事列表/详情 → 报名 → 管理员审核 → 裁判检录 → 成绩录入 → 成绩榜 → 统计图 → 导出。
- [ ] 滑块验证码、RSA 密码加密、头像上传、文件导入、CSV 导出、ECharts 图表均可用。
- [ ] 无控制台报错、无 404 静态资源、无中文乱码。
