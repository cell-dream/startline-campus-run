<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/startline-logo-dark.svg">
    <img src="docs/assets/startline-logo.svg" alt="StartLine 校园体育综合服务平台" width="430">
  </picture>
</p>

# StartLine · 校园体育综合服务平台

Campus Sports Comprehensive Service Platform

校园路跑、阳光长跑、体测、运动会等体育活动的报名、签到、成绩与统计平台。JavaWeb 实训项目，技术栈为 JSP + JSTL + 原生 JS 网页端与 Servlet 6 + JDBC 后端，页面与接口打包在同一个 war 内由 Tomcat 直接渲染。

## 项目结构

```text
startline-campus-run/
├─ backend/                  # Java 后端（Servlet 6 + JDBC + HikariCP）
│  ├─ pom.xml                # maven-war-plugin 通过 webResources 把 ../jsp 一并打进 war
│  └─ src/main/
│     ├─ java/com/startline/api/
│     │  ├─ controller/      # Servlet 接口（认证、赛事、报名、检录、成绩、统计、学生、组织、状态日志等）
│     │  ├─ filter/          # AuthFilter（Session/JWT 鉴权与角色拦截）、PageFilter（页面路由与 JSP 转发）
│     │  ├─ common/          # 统一响应/异常、PageRoutes（32 条页面路由表）
│     │  ├─ service/ dao/ entity/ util/ listener/
│     ├─ resources/          # db.properties.example（本地复制为 db.properties）
│     └─ webapp/             # WEB-INF/web.xml（JSP 页面由 jsp/ 打入 war）
├─ jsp/                      # JSP 前端（随 war 打包，项目唯一前端）
│  ├─ WEB-INF/views/         # 32 个 .jsp 页面 + common/*.jspf 公共片段
│  └─ static/                # css / js / js/pages / js/vendor（ECharts）/ img
├─ db/
│  └─ startline.sql          # 建库脚本（startline_campus_run，27 张表 + 初始数据）
├─ docs/
│  ├─ api.md                 # 前后端接口契约
│  ├─ design/                # 整合文档、前后端文档、类图与时序图补充、用例图（drawio）
│  ├─ prototype/             # 界面原型 PDF / HTML（页面清单 14 项 + 原型图 5 幅）
│  └─ assets/                # Logo、社交预览图等文档素材
├─ uploads/                  # 上传文件目录（含演示样例）
├─ README.md
└─ LICENSE
```

## 功能模块

| 模块 | 内容 |
| --- | --- |
| 账号与权限 | 注册、登录（滑块验证码）、个人资料、角色管理（学生/管理员/裁判账号与启禁用）、学院专业 |
| 赛事中心 | 赛事列表与筛选分页、详情与组别名额展示 |
| 在线报名 | 报名提交与校验、我的报名、审核与审核后复核 |
| 检录与成绩 | 检录签到、路跑/运动会/体测成绩录入、成绩查询与榜单导出 |
| 运动会管理 | 比赛项目、赛程编排、秩序册、单位换算、晋级名单、公示与打印、反馈 |
| 阳光长跑 | 任务配置、路线与打卡点、记录提交与审核、异常检测 |
| 体测管理 | 项目与标准、成绩录入、补测资格审核、我的体测、二维码 |
| 数据统计 | 后台看板、多维度图表统计 |
| 内容运营 | 公告通知、问卷调查与统计 |

## 技术栈

**后端**

- JDK 17
- Servlet 6（Jakarta）
- JSP + JSTL 3.0（`jakarta.tags.core`）+ EL
- MySQL 8 + mysql-connector-j 8.0.33
- HikariCP 5.1.0
- Maven
- Tomcat 11（Context Path：`/api`）

**前端**

- JSP + JSTL + EL：服务端渲染页面骨架、按角色输出菜单、登录用户信息
- 原生 JavaScript（`jsp/static/js`，无框架）：`fetch` 调用后端 JSON 接口（自动携带 Session Cookie）
- ECharts 5（本地 `jsp/static/js/vendor/echarts.min.js`，不使用 CDN）
- 手写 CSS（`jsp/static/css`，颜色 / 字号 / 间距等由 `theme.css` 的 CSS 变量统一）
- 登录态：`HttpSession`（`loginUser`）+ `JSESSIONID`（HttpOnly）

## 本地运行

### 1. 数据库

在项目根目录执行数据库脚本（会创建 `startline_campus_run` 数据库、27 张表和初始数据，可重复执行）：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < db/startline.sql
```

然后复制 `backend/src/main/resources/db.properties.example` 为 `backend/src/main/resources/db.properties`，填写本机 MySQL 账号密码（该文件已被 `.gitignore` 忽略，不要提交）。

### 2. 后端（含 JSP 前端）

用 IDEA 打开 `backend` 目录，等待 Maven 导入，然后：

```bash
cd backend
mvn clean package
```

把 `target/api.war` 放进本机 Tomcat 的 `webapps`，启动后访问：

```text
http://localhost:8080/api/login          登录页（JSP 页面）
http://localhost:8080/api/health         健康检查
```

`/api/health` 返回示例：

```json
{"code":0,"msg":"ok","data":{"service":"startline-api","version":"0.2.0","time":"2026-12-17 08:50:00","db":"UP","onlineUsers":0}}
```

`db` 为 `UP` 说明 HikariCP 连接池和 MySQL 连接正常。在 IDEA 中配置 Tomcat 时，Context path 设为 `/api`。

### 3. 前端（JSP，随 war 部署）

JSP 视图与静态资源位于仓库根目录 `jsp/`，由 `backend/pom.xml` 中 maven-war-plugin 的 `webResources` 配置打进 `api.war`：

- `jsp/WEB-INF/views/**/*.jsp`：32 个页面 + `common/*.jspf` 公共片段
- `jsp/static/**`：`css`、`js`（含 `pages/*.js` 页面脚本与 `vendor/echarts.min.js`）、图片与光标

改完 `jsp/` 下文件后重新 `mvn clean package` 并替换 war 即可（开发时也可直接把 `jsp/` 同步到 Tomcat 解压目录，刷新页面生效）。

### 4. 验证

1. 浏览器打开 `http://localhost:8080/api/login`，登录后按角色进入首页（管理员 `/api/admin/dashboard`、裁判 `/api/referee/checkin`、学生 `/api/events`）。
2. 打开 `http://localhost:8080/api/health`，确认 `code=0`、`db=UP`。
3. 未登录直接访问受保护页面（如 `http://localhost:8080/api/events`）应 302 跳转到 `/api/login?redirect=…`。

## 默认账号

初始化数据内置 3 类角色，密码统一为 `123456`：

| 角色 | 账号 | 说明 |
| --- | --- | --- |
| 管理员 | `admin` | 赛事管理、报名审核、统计看板等后台功能 |
| 裁判 / 检录员 | `referee` | 检录签到、路跑/运动会/体测成绩录入 |
| 学生 | `20250101` | 赛事报名、成绩查询、阳光长跑、体测成绩 |

## 打包与演示

```bash
cd backend && mvn clean package     # 产出 target/api.war（已包含 JSP 页面与静态资源）
```

答辩演示只需本机 Tomcat 一个进程：把 `api.war` 放入 `webapps`，打开 `http://localhost:8080/api/login` 即可。

## 文档索引

| 内容 | 路径 |
| --- | --- |
| 接口契约 | `docs/api.md` |
| 项目计划 / 需求规格 / 数据库设计 | `docs/design/StartLine-整合文档.md` |
| 前端设计说明（JSP） | `docs/design/StartLine-前端文档.md` |
| 后端设计说明 | `docs/design/StartLine-后端文档.md` |
| 用例图（draw.io 可编辑） | `docs/design/StartLine-用例图.drawio` |
| 第 3 章设计补充（类图与时序图） | `docs/design/StartLine-第3章设计补充-类图与时序图.md` |
| 界面原型（页面清单 14 项 + 原型图 5 幅） | `docs/prototype/StartLine-界面原型.pdf`（源文件 `.html`） |

## 许可证

本项目采用 **MIT + No Capture License（MITNC-1.1）**，SPDX 标识为 `LicenseRef-MITNC-1.1`，完整条款见根目录 `LICENSE`。

## 协同规则

- 每天开始先 `git pull`；写完 `git add` → `git commit` → `git push`。
- 提交信息写明模块与内容，例如 `feat: 报名-名额校验`；每日至少一次提交。
- 按模块分工，避免两人同时修改同一文件。
- `db.properties`、`target/`、`.env.local` 等不进 Git（见 `.gitignore`）。
- 接口以 `docs/api.md` 为准，接口有变更先更新契约再写代码。
- 前端只改 `jsp/`；后端只改 `backend/`；页面路由以 `PageRoutes.java` 为准。

## 项目状态

第 1 周（需求与设计）：整合文档、建库脚本、界面原型、可运行工程框架与 32 个页面已完成；前端页面采用 JSP（`jsp/`，项目唯一前端），后端已接入认证、赛事、报名审核、检录成绩、学生组织、阳光长跑、运动会、体测、统计与头像上传接口，2027 年 1 月答辩。
