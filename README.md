<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/startline-logo-dark.svg">
    <img src="docs/assets/startline-logo.svg" alt="StartLine 校园体育综合服务平台" width="430">
  </picture>
</p>

# StartLine · 校园体育综合服务平台

Campus Sports Comprehensive Service Platform

校园路跑、阳光长跑、体测、运动会等体育活动的报名、签到、成绩与统计平台。JavaWeb 实训项目，采用前后端分离架构。

> 说明：课程文档原技术栈为 JSP/JSTL，经指导教师同意，前端改为 Vue 3 前后端分离。后端仍保留 JSTL 3.0 依赖以符合任务清单要求。



## 项目结构

```text
startline-campus-run/
├─ backend/                  # Java 后端（Servlet 6 + JDBC + HikariCP）
│  ├─ pom.xml
│  └─ src/main/
│     ├─ java/com/startline/api/
│     │  ├─ controller/      # Servlet 接口（认证、赛事、报名、检录、成绩、长跑、体测、内容、统计等）
│     │  ├─ common/          # 统一响应/异常、分页基类、参数解析、Excel 与上传工具
│     │  ├─ security/        # JWT 签发校验、AuthFilter 统一鉴权
│     │  ├─ store/           # ApiStore 联调数据仓库（可选持久化到 t_api_state）
│     │  ├─ util/            # DBUtil（HikariCP）、JsonUtil
│     │  └─ listener/        # AppContextListener、OnlineUserListener
│     ├─ resources/          # db.properties.example（本地复制为 db.properties）
│     └─ webapp/             # login.html 验收页、WEB-INF/web.xml
├─ frontend/                 # Vue 3 前端（32 个页面路由）
│  ├─ src/
│  │  ├─ api/                # axios 实例与 12 个业务域接口模块
│  │  ├─ components/         # 基础组件 5 个 + 业务组件 7 个
│  │  ├─ views/              # 32 个页面视图
│  │  ├─ router/ stores/ constants/ composables/ utils/ styles/
│  ├─ tests/                 # Vitest 单元测试
│  └─ Dockerfile  nginx/     # 容器化与 Nginx 配置
├─ db/
│  └─ startline.sql          # 建库脚本（startline_campus_run，25 张表 + 初始数据）
├─ docs/
│  ├─ api.md                 # 前后端接口契约
│  ├─ design/                # 整合文档、前端文档、后端文档、用例图（drawio）
│  ├─ prototype/             # 界面原型 PDF / HTML（页面清单 14 项 + 原型图 5 幅）
│  └─ reports/               # 环境版本核对表、每日实训日报
├─ .github/workflows/        # 前端 CI（lint / test / build / 镜像构建）
├─ README.md
└─ LICENSE
```

## 功能模块

| 模块 | 内容 |
| --- | --- |
| 账号与权限 | 注册、登录（滑块验证码）、个人资料、学院专业、学生管理与批量导入 |
| 赛事中心 | 赛事列表与筛选分页、详情与组别名额展示 |
| 在线报名 | 报名提交与约束校验、我的报名、审核与审核后复核 |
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
- JSTL 3.0（保留依赖）
- MySQL 8 + mysql-connector-j 8.0.33
- HikariCP 5.1.0
- Maven
- Tomcat 10.1+ / 11（Context Path：`/api`）

**前端**

- Vue 3 + Vite 6 + Vue Router 4 + Pinia
- Axios + Element Plus + ECharts 5 + SCSS
- Vitest + ESLint + Prettier

## 本地运行

### 1. 数据库

在项目根目录执行数据库脚本（会创建 `startline_campus_run` 数据库、25 张表和初始数据，可重复执行）：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < db/startline.sql
```

然后复制 `backend/src/main/resources/db.properties.example` 为 `backend/src/main/resources/db.properties`，填写本机 MySQL 账号密码（该文件已被 `.gitignore` 忽略，不要提交）。

### 2. 后端

用 IDEA 打开 `backend` 目录，等待 Maven 导入，然后：

```bash
cd backend
mvn clean package
```

把 `target/api.war` 放进本机 Tomcat 的 `webapps`，启动后访问：

```text
http://localhost:8080/api/health
http://localhost:8080/api/login.html
```

`/api/health` 返回示例：

```json
{"code":0,"msg":"ok","data":{"service":"startline-api","version":"0.2.0","time":"2026-12-17 08:50:00","db":"UP","onlineUsers":0}}
```

`db` 为 `UP` 说明 HikariCP 连接池和 MySQL 连接正常；`login.html` 为后端框架验收用静态登录页，会显示后端与数据库状态。在 IDEA 中配置 Tomcat 时，Context path 设为 `/api`。

### 3. 前端

```bash
cd frontend
npm install
npm run dev
```

访问 `http://localhost:5173`。Vite 已配置代理，`/api` 转发到 `http://localhost:8080`。

常用脚本：

| 命令 | 说明 |
| --- | --- |
| `npm run dev` | 本地开发 |
| `npm run build` | 生产构建（产物 `frontend/dist`） |
| `npm run lint` | ESLint 检查（0 warning） |
| `npm run test` | Vitest 单元测试 |
| `npm run format` | Prettier 格式化 |

### 4. 验证

1. 浏览器打开 `http://localhost:8080/api/login.html`，看到登录页且下方显示"后端已连通 / 数据库连接正常"。
2. 打开 `http://localhost:8080/api/health`，确认 `code=0`、`db=UP`。
3. 前端执行 `npm run lint`、`npm run test`、`npm run build` 均通过。

## 默认账号

初始化数据内置 3 类角色，密码统一为 `123456`：

| 角色 | 账号 | 说明 |
| --- | --- | --- |
| 管理员 | `admin` | 赛事管理、报名审核、统计看板等后台功能 |
| 裁判 / 检录员 | `referee` | 检录签到、路跑/运动会/体测成绩录入 |
| 学生 | `20250101` | 赛事报名、成绩查询、阳光长跑、体测成绩 |

## 打包与演示

```bash
# 后端
cd backend && mvn clean package

# 前端
cd frontend && npm run build
```

前端构建产物在 `frontend/dist`。答辩演示可以：

1. 本机 Tomcat 跑后端 + Vite 跑前端；
2. 或把 `dist` 复制到后端 war 中同源部署，只开 Tomcat；

## 文档索引

| 内容 | 路径 |
| --- | --- |
| 接口契约 | `docs/api.md` |
| 项目计划 / 需求规格 / 数据库设计 | `docs/design/StartLine-整合文档.md` |
| 前端设计说明 | `docs/design/StartLine-前端文档.md` |
| 后端设计说明 | `docs/design/StartLine-后端文档.md` |
| 用例图（draw.io 可编辑） | `docs/design/StartLine-用例图.drawio` |
| 界面原型（页面清单 14 项 + 原型图 5 幅） | `docs/prototype/StartLine-界面原型.pdf`（源文件 `.html`） |
| 环境版本核对表 | `docs/reports/环境版本核对表.docx` |
| 实训日报 | `docs/reports/企业应用开发实训日报表_12XX_姓名.docx` |

## 协同规则

- 每天开始先 `git pull`；写完 `git add` → `git commit` → `git push`。
- 提交信息写明模块与内容，例如 `feat: 报名-名额校验`；每日至少一次提交。
- 按模块分工，避免两人同时修改同一文件。
- `db.properties`、`node_modules/`、`dist/`、`target/`、`.env.local` 等不进 Git（见 `.gitignore`）。
- 接口以 `docs/api.md` 为准，接口有变更先更新契约再写代码。

## 项目状态

第 1 周（需求与设计）：整合文档、建库脚本、界面原型、可运行工程框架与 32 个前端页面已完成；后端业务接口按 `docs/api.md` 持续接入中，2027 年 1 月答辩。
