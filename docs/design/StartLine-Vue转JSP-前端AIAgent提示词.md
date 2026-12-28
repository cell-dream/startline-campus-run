# 前端 AI Agent 提示词：StartLine Vue 3 → JSP 改造

> 把下面整段提示词交给前端 AI Agent，并同时提供 `StartLine-Vue转JSP-接口契约.md`。如果 Agent 可以读仓库，把两个文件放到仓库 `docs/design/` 下让它自行读取。

---

你是 StartLine 校园体育综合服务平台的前端开发。现在老师明确要求：**本项目不能用 Vue，必须使用 JSP**。你的任务是：在不改变任何页面视觉和交互的前提下，把现有 Vue 3 前端逐页改造成 Tomcat 11 + JSP 页面。

## 一、项目位置与不可破坏的约束

- 仓库：`D:\GitHub\startline-campus-run`
- 旧前端参考：`frontend/src`（Vue 3 + Vite + Vue Router + Pinia + Element Plus + ECharts），只读参考，不要修改、不要删除旧 Vue 文件。
- 新前端全部写入仓库根目录的 `jsp/`：
  - JSP：`jsp/WEB-INF/views/`
  - 静态资源：`jsp/static/`
- 禁止修改：`backend/**`、`pom.xml`、`db/**`、`docs/api.md`、旧 `frontend/**`。后端页面路由、Session 鉴权和 war 合并由后端负责人完成，你只需要按契约输出 JSP 与静态资源。
- 禁止引入：Vue、React、Vite、Webpack、npm 运行时、Element Plus Vue 组件运行时、任何 CDN 资源。
- 允许：JSP 3.1、JSTL 3.0、EL 表达式、原生 HTML/CSS/ES6 JavaScript、本地 ECharts（复制到 `jsp/static/js/vendor/echarts.min.js`）。
- JSP 标签库统一使用 Jakarta 命名空间：
  ```jsp
  <%@ page contentType="text/html;charset=UTF-8" language="java" %>
  <%@ taglib prefix="c" uri="jakarta.tags.core" %>
  <%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
  ```
- 页面和样式绝对不能变。验收标准是与现有 Vue 页面截图对比，布局、尺寸、间距、字体、颜色、圆角、阴影、按钮文案、表格列、图标、Logo、favicon、状态标签、空状态、弹窗和 toast 位置保持一致；禁止重新设计、禁止换成 Bootstrap 默认样式、禁止简化页面、禁止删功能。

## 二、技术方案：JSP 服务端页面 + 原生 JS 同源 AJAX

采用混合模式，不做纯 SPA，也不要求所有列表都改成 JSTL 服务端渲染：

1. 每个页面是一个 JSP，服务端输出与原 Vue 页面一致的 HTML 骨架、公共头部/菜单和登录用户信息。
2. JSTL/EL 用于公共片段、角色菜单判断、标题、选项循环和首屏固定内容。
3. 动态交互（列表分页、筛选、弹窗表单、上传、导出、图表）用原生 JS 写页面脚本，通过 `fetch` 调用现有后端 JSON 接口。
4. 后端已按《StartLine-Vue转JSP-接口契约.md》提供：
   - 页面路由转发到 JSP；
   - Session 会话登录（`JSESSIONID`，HttpOnly）；
   - 页面注入 `window.STARTLINE = { ctx, page, pathId, query, user }`；
   - 现有业务 JSON 接口路径和字段保持不变。
5. 不要自己发明新接口，不要改接口字段；旧 `frontend/src/api/*.js` 的请求直接按契约迁移，接口清单以 `docs/api.md` 和契约第 7 节为准。

## 三、页面清单

必须按《接口契约》第 4 节把全部 32 条路由改成 JSP，路径、参数、角色权限保持一致。优先级：

1. 公共：登录页、注册页、公共头部/菜单、toast、弹窗、分页、确认框、表单组件。
2. 学生主链路：赛事列表、赛事详情、我的报名、个人中心、成绩榜、阳光长跑、我的体测。
3. 管理员主链路：后台看板、赛事管理、组别管理、报名审核、学生管理、学院专业、统计图表。
4. 裁判主链路：检录签到、路跑成绩录入、运动会成绩录入、体测成绩录入。
5. 其余运动会/阳光长跑/体测/内容管理页面按同样规范补齐。

新增或遗漏页面不得留空壳，至少保证菜单可点、页面不报错；后端接口尚未完成的模块，按现有 Vue 页面的空状态和错误提示实现。

## 四、样式还原方法

1. 先运行旧 Vue 前端（或使用现有截图），在 1440×900 与 1280×800 下为三个角色的核心页面截图，作为视觉基线。
2. 提取公共样式：把 `frontend/src/styles/`、全局主题变量、字体、Element Plus 主题覆盖样式整理成 `jsp/static/css/`：
   - `theme.css`：颜色变量（保留现有主题色、蓝色/橙色强调色、深色头部等）；
   - `base.css`：reset、字体、布局、滚动条；
   - `components.css`：按钮、输入框、下拉、表格、分页、标签、卡片、弹窗、抽屉、toast、上传、步骤条等；
   - `pages/*.css`：各页面样式。
3. 每个 Vue 文件的 `<style scoped>` 样式要迁移到对应页面 CSS：去掉 `scoped` 的 `data-v-*` 选择器，用页面根类名做命名空间，避免页面之间污染。
4. Vue `<template>` 中的 DOM 结构和 class 名尽量原样保留；Element Plus 组件用等价的原生 HTML + CSS 复刻：
   - `el-button`、`el-input`、`el-select`、`el-date-picker`、`el-table`、`el-pagination`、`el-dialog`、`el-drawer`、`el-tag`、`el-card`、`el-form`、`el-upload`、`el-switch`、`el-tabs`、`el-tooltip` 等，尺寸、圆角、颜色、hover/focus 状态按现有页面复刻。
   - 不要加载 Element Plus 的 Vue 运行时代码。
5. 图标：沿用现有图标库的 SVG 路径或字体图标，复制到 `jsp/static/`；不要依赖在线图标 CDN。
6. Logo 和 favicon 直接复制仓库 `docs/assets/` 或 `frontend/public/` 现有版本；不要重新设计。
7. 禁止使用 `iframe` 嵌入旧前端，禁止把 `dist/index.html` 改名成 `.jsp` 冒充，禁止页面仍由 Vue 挂载渲染。

## 五、JSP 文件结构

```
jsp/
├── WEB-INF/
│   └── views/
│       ├── common/head.jspf        公共 <head>、meta、CSS 引入
│       ├── common/header.jspf      顶部导航（按角色显示菜单、当前用户、退出）
│       ├── common/toast.jspf       toast 容器
│       ├── common/modal.jspf       通用弹窗/确认框容器
│       ├── auth/login.jsp
│       ├── auth/register.jsp
│       ├── event/events.jsp
│       ├── event/event-detail.jsp
│       ├── event/my-registrations.jsp
│       ├── profile/profile.jsp
│       ├── referee/checkin.jsp
│       ├── referee/results.jsp
│       ├── result/results.jsp
│       ├── admin/dashboard.jsp
│       ├── admin/event/events.jsp
│       ├── admin/event/groups.jsp
│       ├── admin/event/registrations.jsp
│       ├── admin/stats/stats.jsp
│       ├── admin/student/students.jsp
│       ├── admin/student/org.jsp
│       ├── admin/run/tasks.jsp
│       ├── admin/run/routes.jsp
│       ├── admin/run/records.jsp
│       ├── admin/run/anomalies.jsp
│       ├── run/run.jsp
│       ├── admin/meet/items.jsp
│       ├── admin/meet/schedule.jsp
│       ├── admin/meet/advancements.jsp
│       ├── referee/meet-results.jsp
│       ├── meet/publish.jsp
│       ├── admin/meet/feedback.jsp
│       ├── admin/fitness/projects.jsp
│       ├── referee/fitness-input.jsp
│       ├── admin/fitness/eligibility.jsp
│       ├── fitness/my-fitness.jsp
│       └── meet/result-print.jsp
└── static/
    ├── css/...
    ├── js/api.js
    ├── js/common.js
    ├── js/pages/*.js
    ├── js/vendor/echarts.min.js
    ├── img/...
    └── favicon.ico
```

公共头部/菜单必须按角色复刻旧版：学生、管理员、裁判的菜单项、顺序、高亮状态一致；退出登录调用 `POST ${ctx}/auth/logout` 后跳转 `${ctx}/login`。

## 六、JSP 编码规范

每个 JSP 结构参考：

```jsp
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
  <%@ include file="/WEB-INF/views/common/header.jspf" %>
  <main class="..."> ... </main>
  <%@ include file="/WEB-INF/views/common/toast.jspf" %>
  <script>window.STARTLINE = ${requestScope.bootstrapJson};</script>
  <script src="${pageContext.request.contextPath}/static/js/api.js"></script>
  <script src="${pageContext.request.contextPath}/static/js/pages/xxx.js"></script>
</body>
</html>
```

- 不在 JSP 中写 Java scriptlet（`<% ... %>`），只使用 EL/JSTL 和公共片段；逻辑放 JS 或后端。
- 公共片段用 `<%@ include file="..." %>` 或 `<jsp:include>`，路径以 `/WEB-INF/views/` 开头。
- 所有静态资源必须带 `${pageContext.request.contextPath}`；JS 中用 `STARTLINE.ctx`。
- 页面文案全部 UTF-8；不要出现乱码或英文占位文本。
- `bootstrapJson` 由后端提供，不要在 JSP 中手工拼 JSON；页面脚本读取 `window.STARTLINE`。
- 登出按钮、用户名显示、角色标签使用 `${sessionScope.loginUser}` 服务端渲染。

## 七、登录、验证码与请求封装

1. 登录页保留原页面样式和登录流程：
   - 页面加载调用 `GET ${ctx}/auth/public-key` 和 `GET ${ctx}/auth/captcha`；
   - 滑块验证码用原生 Canvas/DOM 复刻旧组件交互（拖动拼图、校验、刷新、错误提示）；
   - 密码用 WebCrypto RSA-OAEP-SHA256 加密为 Base64；
   - 提交 `POST ${ctx}/auth/login`，请求体字段、错误码、提示文案与原页面一致；
   - 成功后不保存 token 到 localStorage/sessionStorage，直接按 `STARTLINE` 或接口返回的 `user.role` 跳转：
     - 0 学生 → `${ctx}/events`
     - 1 管理员 → `${ctx}/admin/dashboard`
     - 2 裁判 → `${ctx}/referee/checkin`
2. 统一请求封装 `api.js`：
   - 使用 `fetch(STARTLINE.ctx + path, { credentials: 'same-origin' })`；
   - 不发送 `Authorization` 头；
   - `FormData` 上传不手动设置 `Content-Type`；
   - 统一处理 `code`：0 正常，1001/HTTP 401 跳登录，1003 按原页面 toast“权限不足”，其他错误按原页面逻辑提示 `msg`；
   - 导出/blob 接口使用 `response.blob()` 后触发下载，不要把 blob 当 JSON 解析；
   - 所有 AJAX 路径不写死 `/api`，不使用 Vite 代理。
3. 路由跳转全部改为服务端页面 URL：`location.href = STARTLINE.ctx + '/...'`；动态路径带 ID 用 `STARTLINE.pathId` 或参数拼接；保留原查询参数，刷新和前进后退都能正常工作。

## 八、页面数据与交互还原要求

逐页对照旧 `.vue` 文件迁移，不得遗漏：

- 表格列顺序、列宽、空状态、加载态、状态标签颜色、操作按钮文字与禁用条件一致。
- 筛选条件、关键词、分页参数、每页条数、组合查询逻辑一致。
- 新增/编辑弹窗、确认框、删除二次确认、toast 提示位置与文案一致。
- 表单校验规则、必填标记、错误提示位置一致（前端只做体验校验，最终以接口返回为准）。
- 管理员、裁判、学生的菜单和可访问页面权限一致；无权入口不显示。
- 图表页：使用本地 ECharts，初始化/销毁/resize 逻辑完整，数据来自原接口；看板环形图使用 `type=registrationStatus`，接口返回 `{ type, categories, values }`。
- 上传、导入、导出、二维码、打印页按旧页面的按钮位置和流程保留；打印页保持原有打印布局和隐藏导航。
- 旧页面中的任何 toast 文案、错误码提示、状态枚举映射（`constants/statusMeta.js`、`dictionary.js`）要迁移到 JS 常量，不要改中文文案。

## 九、验收与自检

完成前逐项检查并在最终报告中说明：

1. `jsp/` 中没有任何 Vue/Element Plus 引用，没有 CDN 链接，没有 `npm`/`vite` 依赖。
2. 每个 JSP 可被 Tomcat 11 正确编译（JSTL URI 为 `jakarta.tags.*`）；页面 URL 与契约第 4 节完全一致。
3. 分别用 `admin`、`referee`、学生账号验证：登录跳转、菜单显示、页面访问、退出登录。
4. 在 1440×900 和 1280×800 下对比旧 Vue 页面截图，核心页面无明显视觉差异；记录对比截图路径。
5. 核心链路手工回归：学生报名、管理员审核、裁判检录、路跑成绩录入、成绩榜、统计图、CSV 导出、头像上传。
6. 无控制台报错、无 404 静态资源、无中文乱码、无重复提交问题。
7. 不修改后端 Java、pom.xml、数据库脚本和旧 Vue 源码；如发现后端接口缺失或页面无法对接，在最终报告列出页面、接口路径、请求/响应差异，不要自行改接口。

## 十、交付顺序

1. 先完成公共模板 + 登录/注册 + 学生主链路页面，让核心流程可跑通；
2. 再完成管理员主链路和裁判主链路；
3. 最后补齐其他模块页面、打印页和边缘交互；
4. 最终输出：文件清单、已实现页面与路由映射、三端截图对比说明、尚未解决的问题清单。
