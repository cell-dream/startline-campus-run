# StartLine · 校园体育综合服务平台 — 后端开发文档

> **文档版本**：V4.0（JSP 技术栈）
> **上游依据**：《StartLine-整合文档》第 5/6/8/10 章（功能清单、模块需求说明、业务规则 R1—R21、接口契约）
> **适用对象**：后端负责人；前端对接人：前端负责人（网页端）
> **仓库**：[cell-dream/startline-campus-run](https://github.com/cell-dream/startline-campus-run) `backend/` 目录；接口契约 `docs/api.md`

---

## 1. 后端定位与职责边界

**后端是基于 Servlet 6 + JDBC 的分层 JavaWeb 应用，context path 为 `/api`，承担业务规则的最终裁决；网页端为本 war 内的 JSP 页面（JSP + JSTL 服务端渲染），以 HttpSession 为登录态，JSON 接口同时兼容无状态 JWT（Bearer），接口设计保持客户端无关。**

| 后端职责 | 边界（不在本层处理） |
| --- | --- |
| 校验全部输入（时间窗、名额、约束、角色、数据归属） | 信任客户端传入的状态（前端校验不作为安全依据） |
| 事务与并发正确性（名额不超卖、审核幂等、状态机合法、导入分批一致） | JSP 页面模板与静态资源（`jsp/`，随 war 打包）、打印排版样式 |
| 统一响应 `{code, msg, data}`、统一异常、401/403 | 在线支付、短信通知（预留字段，均为后续扩展方向） |
| 会话 / JWT 双通道鉴权、角色拦截（`AuthFilter` + `PageFilter`）、越权防护 | 令牌的客户端存储与展示 |
| Excel 流式解析、评分标准计算、赛程编排、单位换算、二维码生成与缓存 | 打印排版（前端打印样式） |
| 成绩查询缓存（空间 / 时间局部性）与写后失效 | 浏览器本地缓存（网页端自行管理） |

职责划分原则：前端负责交互体验，后端负责业务正确性与数据一致性，全部业务判断均在本层完成。

## 2. 技术栈与版本

| 依赖 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 17.0.21 | 编译与运行 |
| Servlet | 6.0（Jakarta EE） | `jakarta.servlet.*` 包名 |
| JSP / JSTL | Jakarta Pages（Tomcat 11 内置）+ JSTL 3.0（`jakarta.tags.core`） | `jsp/WEB-INF/views` 页面模板与 `jsp/static` 静态资源，由 pom 的 `webResources` 打进 war |
| Tomcat | 11.0.26 | 本机调试 + Docker 基础镜像（tomcat:11-jdk17） |
| MySQL | 8.0.45 | utf8mb4、InnoDB |
| Maven | 3.x | 打包 `target/api.war` |
| jjwt | 0.12.x | JWT 签发与校验（HS256，密钥来自环境变量） |
| Apache POI | 5.x | 学生 / 体测 / 晋级名单 Excel 解析与模板（SXSSF 流式写，XSSF 流式读） |
| ZXing | 3.5.x | 体测二维码生成（PNG） |
| HikariCP | 5.x | 连接池 |
| Caffeine | 3.x | 本地缓存（TTL + 容量上限） |
| Jackson | 2.x | JSON 序列化统一出口 |

## 3. 项目结构与分层规范

### 3.1 完整目录树

```
backend/
├─ pom.xml
├─ Dockerfile                     # tomcat:11-jdk17 基础镜像 + api.war
└─ src/main/
   ├─ java/com/startline/
   │  ├─ common/                  # 通用基础件
   │  │  ├─ result/               # ApiResponse.java, PageResult.java
   │  │  ├─ exception/            # BizException.java, GlobalExceptionHandler.java
   │  │  └─ constant/             # DictConst.java（状态字典）, ErrorCode.java（附录 C）
   │  ├─ auth/                    # 认证与授权
   │  │  ├─ JwtUtil.java          # 签发 / 校验 / 黑名单
   │  │  ├─ JwtFilter.java        # 解析 Authorization，注入用户上下文
   │  │  ├─ RoleFilter.java       # 按路径前缀校验角色
   │  │  ├─ PasswordUtil.java     # SHA-256(salt + 明文)
   │  │  └─ CaptchaUtil.java      # 滑块拼图验证码
   │  ├─ controller/              # 按业务域分子包；只做参数接收、调 service、写响应
   │  │  ├─ system/               # HealthController, AuthController, StudentAdminController, OrgAdminController
   │  │  ├─ event/                # EventController, EventAdminController, GroupAdminController,
   │  │  │                        # RegistrationController, RegistrationAdminController
   │  │  ├─ referee/              # CheckinController, RunResultController, MeetResultController
   │  │  ├─ meet/                 # MeetItemController, ScheduleController, OrderbookController,
   │  │  │                        # AdvancementController, MeetResultController, MeetPublicController, FeedbackController
   │  │  ├─ run/                  # RunController（学生端）, RunAdminController
   │  │  ├─ fitness/              # FitnessController（学生端）, FitnessAdminController
   │  │  ├─ content/              # NoticeController, SurveyController, NoticeAdminController, SurveyAdminController
   │  │  └─ stats/                # StatsAdminController
   │  ├─ service/                 # 业务逻辑 + 事务边界；与 controller 同构分子包
   │  │  ├─ system/               # AuthService, StudentService(含导入), OrgService
   │  │  ├─ event/                # EventService, RegistrationService(报名/审核/复核)
   │  │  ├─ meet/                 # MeetItemService, ScheduleService(编排), OrderbookService,
   │  │  │                        # AdvancementService, MeetResultService, FeedbackService
   │  │  ├─ run/                  # RunTaskService, RouteService, RunRecordService(含异常检测), RunAuditService
   │  │  ├─ fitness/              # FitnessProjectService, FitnessStandardService, FitnessRecordService,
   │  │  │                        # FitnessScoreService(评分), EligibilityService, QrCodeService
   │  │  ├─ content/              # NoticeService, SurveyService
   │  │  └─ stats/                # StatsService
   │  ├─ dao/                     # JDBC：PreparedStatement，只管 SQL；与 service 同构
   │  ├─ entity/                  # 与表一一对应（小驼峰）
   │  │  ├─ system/               # SysUser, SysCollege, SysMajor, SysLoginLog
   │  │  ├─ event/                # RaceEvent, RaceGroup, RaceRegistration, RaceCheckin, RaceResult
   │  │  ├─ meet/                 # MeetItem, MeetSchedule, MeetAdvancement, MeetFeedback
   │  │  ├─ run/                  # RunTask, RunRoute, RunCheckpoint, RunRecord, RunAnomaly
   │  │  ├─ fitness/              # FitnessProject, FitnessStandard, FitnessRecord, FitnessEligibility
   │  │  └─ content/              # SysNotice, SysSurvey, SysSurveyAnswer
   │  ├─ cache/                   # 缓存（见第 9 节）
   │  │  ├─ LocalCache.java       # Caffeine 封装：TTL + 容量 + 写后失效统一入口
   │  │  └─ CacheKeys.java        # 缓存键定义（唯一命名源）
   │  ├─ util/
   │  │  ├─ DbUtil.java           # 连接池获取 / 事务模板
   │  │  ├─ JsonUtil.java         # Jackson 统一序列化
   │  │  ├─ ExcelUtil.java        # POI 流式读 + 模板生成 + 回执组装
   │  │  ├─ QrCodeUtil.java       # ZXing PNG 生成
   │  │  ├─ UnitConvertUtil.java  # 径赛单位换算（唯一实现）
   │  │  ├─ BibNoUtil.java        # 参赛号生成
   │  │  └─ RankUtil.java         # 排名重算（跳跃排名）
   │  └─ listener/
   │     └─ AppContextListener.java   # 启动初始化连接池与缓存；Session 统计（在线人数）
   ├─ resources/
   │  ├─ db.properties.example    # 模板进 Git；db.properties 用环境变量注入，不进 Git
   │  └─ db.sql                   # 全模块建表 + 初始数据，可重复执行
   └─ webapp/
      └─ WEB-INF/web.xml
```

> 仓库根目录 `jsp/`（32 个 JSP 视图 + `common/*.jspf` + `static/`）由 `backend/pom.xml` 的 maven-war-plugin `webResources` 打进 war；页面路由表在 `common/PageRoutes.java`（32 条），`PageFilter` 按会话校验并 forward 到 `/WEB-INF/views/**/*.jsp`。

### 3.2 分层与命名规范

1. Controller 只做参数接收与响应封装；Service 承载全部业务校验与事务；DAO 只写 SQL；**禁止跨层调用**（Controller 不触 DAO）。
2. 类名 UpperCamelCase 与文件一致；方法 lowerCamelCase 动词开头；常量 UPPER_SNAKE_CASE 集中在 `constant/`；一类一文件。
3. 接口路径规范：`/api/{域}/{资源复数}`；管理端 `/api/admin/{域}/...`；动作用 POST `/{id}/{action}`；公开端 `/api/meet/*`、`/api/results`。
4. 统一响应用 `ApiResponse.ok(data)` / `ApiResponse.fail(code, msg)`；业务异常抛 `BizException(code, msg)`，由 `GlobalExceptionHandler` 统一转换，禁止向前端暴露堆栈。
5. 所有 SQL 使用 PreparedStatement；JSON 输出统一走 `JsonUtil`；时间统一 ISO；成绩统一秒。

## 4. 数据库设计

库名 `startline`，utf8mb4 / InnoDB。**万人规模下所有高频查询条件必须建索引**（4.4 节）。ER 图用 EA 12 出图，`db.sql` 可重复执行。

### 4.1 关系全景

```
sys_college 1─n sys_major 1─n sys_user 1─n race_registration / run_record / fitness_record
race_event 1─n race_group 1─n race_registration 1─1 race_checkin / race_result
race_event(type=运动会) 1─n meet_item 1─n meet_schedule 1─n meet_advancement；meet_result 挂 meet_schedule
run_task 1─n run_record n─1 run_route 1─n run_checkpoint；run_record 1─0..1 run_anomaly
fitness_project 1─n fitness_standard；fitness_record 1─0..1 fitness_eligibility
sys_user 1─n sys_notice(发布) / sys_survey_answer / meet_feedback / sys_login_log
```

### 4.2 核心表结构（沿用 V2，字段不变）

`sys_user`、`race_event`、`race_group`、`race_registration`、`race_checkin`、`race_result`、`sys_login_log` 七张表结构见仓库 `db.sql`；要点：`race_registration` 含 `UNIQUE(event_id, user_id)`、`bib_no` UNIQUE、`recheck_status`（0 未复核 / 1 通过 / 2 不通过）；`race_group.signed_count` 为条件更新对象；`race_result.chip_time` 单位秒。

### 4.3 新增表结构

**组织与学生档案**

| 表 | 关键列 | 说明 |
| --- | --- | --- |
| sys_college | id, name, status(1 启用/0 停用) | 学院；有学生或报名数据时禁止删除，仅停用 |
| sys_major | id, college_id, name, status | 专业，FK → sys_college |
| sys_user（扩展列） | college_id, major_id | 关联组织机构；批量导入回填 |

**运动会**

| 表 | 关键列 | 说明 |
| --- | --- | --- |
| meet_item | id, event_id, name, type(0 径赛/1 田赛), distance_or_spec, gender_scope, top_n(晋级名额), by_best_score(是否最好成绩补位) | 比赛项目 |
| meet_schedule | id, event_id, item_id, round(0 预赛/1 决赛), heat(组次), lane(道次), place(场地), start_time, status(0 待编排/1 已编排/2 进行中/3 已结束) | 赛程与组次道次 |
| meet_advancement | id, schedule_id(预赛), user_id, from_heat, rank, score, source(0 规则生成/1 导入), imported_at | 晋级名单；UNIQUE(schedule_id, user_id) |
| meet_feedback | id, event_id, user_id, content, reply, status(0 待处理/1 已回复/2 已关闭) | 反馈信息 |

**阳光长跑**

| 表 | 关键列 | 说明 |
| --- | --- | --- |
| run_task | id, term, start_date, end_date, required_times, min_distance_m, max_distance_m, pace_min_s, pace_max_s, status | 学期任务 |
| run_route | id, name, distance_m, status | 路线 |
| run_checkpoint | id, route_id, seq(顺序), name, longitude, latitude, status | 打卡点；UNIQUE(route_id, seq) |
| run_record | id, user_id, task_id, route_id, start_time, end_time, distance_m, avg_pace_s, status(0 待审核/1 通过/2 驳回/3 异常待处理), reject_reason, checkpoint_seq(逗号序序列) | 跑步记录 |
| run_anomaly | id, record_id, anomaly_type(1 配速超阈/2 打卡缺序/3 里程超限/4 时间窗异常), detail, status(0 待处理/1 判定无效/2 恢复待审核), handled_at | 异常检测结果 |

**体测**

| 表 | 关键列 | 说明 |
| --- | --- | --- |
| fitness_project | id, name, unit(s/cm/次), weight(总分权重) | 体测项目 |
| fitness_standard | id, project_id, gender, score, threshold_min, threshold_max | 评分标准区间（线性插值取上界分） |
| fitness_record | id, user_id, project_id, term, raw_value, score, grade(优秀/良好/及格/不及格), status(1 有效/2 待补测/3 免测), recorder_id | 原始成绩 + 评分结果分离（录入与评分解耦）；UNIQUE(user_id, project_id, term) |
| fitness_eligibility | id, user_id, term, reason, status(1 待审核/2 通过/3 不通过), reviewer_id, reviewed_at | 补测资格 |

**内容运营**

| 表 | 关键列 | 说明 |
| --- | --- | --- |
| sys_notice | id, title, content, scope(0 全体/1 指定学院), college_ids, status(0 草稿/1 已发布/2 已下线), publisher_id, published_at | 公告 |
| sys_survey | id, title, description, questions(JSON: [{id, title, type, options[]}] ), status, start_at, end_at | 问卷（题干结构化 JSON） |
| sys_survey_answer | id, survey_id, user_id, answers(JSON), submitted_at | UNIQUE(survey_id, user_id) 每人一次 |
| sys_qr_file（缓存目录约定） | — | 体测二维码 PNG 落盘 `uploads/qr/{userId}_{term}.png`，不建表，文件即缓存 |

### 4.4 索引与容量设计（1 万学生规模）

| 表 | 必建索引 |
| --- | --- |
| sys_user | UNIQUE(student_no)、UNIQUE(username)、(college_id, major_id, class_name)、(role, status) |
| race_registration | UNIQUE(event_id, user_id)、(event_id, status)、(user_id) |
| race_result / meet_schedule | (event_id)、UNIQUE(registration_id 或 schedule_id) |
| run_record | (user_id, task_id)、(task_id, status)、(status) |
| fitness_record | UNIQUE(user_id, project_id, term)、(term, project_id, score) |
| sys_survey_answer | UNIQUE(survey_id, user_id) |

容量预估：学生 10,000 行、报名单赛事 ≤ 10,000 行、跑步记录一学期 ≤ 10 万行、体测记录 ≤ 8 万行 —— 均在单表千万级以内，InnoDB + 上述索引可支撑；统计查询全部带时间或赛事维度过滤，避免全表聚合。

## 5. 统一响应与异常处理

```json
{ "code": 0, "msg": "ok", "data": {} }
```

- `code` 语义见整合文档附录 C（0 成功；1001 参数错误；1002 未认证；1003 权限不足；2001 业务规则不满足；2002 状态冲突；2003 数据不存在；3001 文件不合规；5000 系统异常）。
- HTTP 与业务码并行：401（未认证）、403（权限不足）、200 + code≠0（业务失败）、500（系统异常）。
- `BizException` 携带 code 与面向用户的 msg；`GlobalExceptionHandler` 兜底未知异常：记录日志 + `fail(5000, "系统异常")`。
- 分页统一 `{page, size, total, pages, list}`；`size` 默认 10、最大 50。

## 6. JWT 认证设计（R14）

| 项 | 设计 |
| --- | --- |
| 签发 | 登录成功签发 accessToken（HS256，2 小时）+ refreshToken（7 天）；载荷 `{uid, role, iat, exp}`；密钥从环境变量 `JWT_SECRET` 注入 |
| 携带 | 请求头 `Authorization: Bearer <accessToken>`；JwtFilter 统一解析并注入用户上下文 |
| 刷新 | `POST /api/auth/refresh`：校验 refreshToken（独立签名段），签发新双令牌；refreshToken 一次性使用 |
| 注销 | `POST /api/auth/logout`：当前 jti 加入内存黑名单（Caffeine，TTL = 剩余有效期），黑名单随令牌自然过期 |
| 状态双校验 | JwtFilter 校验签名后回查 `sys_user.status`；账号被禁用立即返回 401，不依赖令牌剩余时间 |
| 改密 | `PUT /api/auth/password` 成功后将该用户全部未过期 jti 加入黑名单 |
| 语义 | 缺失 / 无效 / 过期 / 黑名单 → 401；角色不符 → 403 |
| 滑块验证码 | 登录前获取（captchaKey + 背景图/拼图块 + 逻辑尺寸），5 分钟有效、一次性校验，允许 ±5 逻辑像素误差 |

> **JSP 页面登录**：`POST /auth/login` 成功后同时写入 `HttpSession`（`loginUser`，含 `id / username / realName / role`）并返回 `Set-Cookie: JSESSIONID; Path=/api; HttpOnly`；页面请求由 `PageFilter` 按会话校验并 forward 到 `/WEB-INF/views/**/*.jsp`（未登录 302 `/login?redirect=…`，角色不符 302 角色首页）；JSON 接口由 `AuthFilter` 同时接受 HttpSession 与 `Authorization: Bearer` 两种通道，每个请求都回查数据库 `status / role`；`POST /auth/logout` 同时使会话失效。

> Session 用于 JSP 页面登录态（`loginUser`）与在线人数统计；JWT 通道保留给非浏览器客户端（登录、刷新、注销黑名单均可用），两条通道共用同一套角色与用户状态校验。JSP 会话随 Tomcat 实例保存，多实例部署需会话粘滞。

## 7. 业务规则实现要点（R1—R21）

### 7.1 防超卖与报名约束（R2、R3、R5）

```sql
-- 占额：影响行数 = 0 即名额已满，回滚
UPDATE race_group SET signed_count = signed_count + 1
 WHERE id = ? AND signed_count < quota;
-- 释放：影响行数 = 0 说明无可释放占额
UPDATE race_group SET signed_count = signed_count - 1
 WHERE id = ? AND signed_count > 0;
```

- 报名校验顺序：登录态 → 赛事状态 / 窗口 → 组别状态 → 约束（名额 / 性别 / 学院专业）→ 重复（UNIQUE 兜底）→ 账号状态；全部通过后事务内占额 + 插入 + 生成参赛号。
- 并发压测 500 并发为 M2 验收项。

### 7.2 审核幂等与审核后复核（R4）

```sql
UPDATE race_registration SET status = ?, reviewer_id = ?, reviewed_at = NOW(), reject_reason = ?
 WHERE id = ? AND status = 0;   -- 仅待审核可处理，重复点击影响 0 行
```

- 通过后同步执行**资格复核**：校验学生学院 / 专业 / 性别与组别约束、账号状态；不通过自动置为驳回（status=2）并释放名额，复核结果写入 `recheck_status` 与原因。
- `POST /api/admin/registrations/recheck` 支持批量复核已通过报名（约束调整后使用）。

### 7.3 路跑成绩与排名（R7）

配速 `pace = round(chip_time / distance_km)`；写入 / 修改后按赛事全量重算总排名与组别排名（跳跃排名 1,1,3），与成绩写入同一事务；`RankUtil` 为唯一实现。

### 7.4 学生批量导入（R13）

- 仅 .xlsx ≤ 5MB；POI 流式读取，逐行校验（必填、格式、学号 / 用户名唯一、学院 / 专业存在）。
- **每 500 行一个事务**提交；失败行跳过并记录 `{row, reason}`；导入完成返回 `{total, success, failures[]}`；模板下载接口返回标准 xlsx。
- 大文件不落内存：SXSSF / 流式读取；导入日志（操作人、时间、行数）入库。

### 7.5 运动会编排与晋级（R15、R16、R17）

- **时间编排**（`ScheduleService.generate`）：读取项目与参赛名单 → 同项目蛇形分组分道（按报名序或成绩排序）→ 同场地按时间轴排布，径赛间隔 ≥ 项目最短用时、田赛按轮次顺排 → 冲突检测（场地、时间、人员跨项目冲突）→ 输出赛程并保存（status=1）；手工调整保存时重新执行冲突校验，非法编排拒绝保存（2002）。
- **晋级生成**：预赛成绩按"每组前 N 名 + 全体剩余最好成绩补足决赛席位"排序生成；支持 Excel 导入覆盖（source=1 留痕）。
- **单位换算**：数据库统一秒（0.01s 精度）；`UnitConvertUtil` 提供 `seconds ↔ m'ss" ↔ 分:秒.毫秒` 双向换算，前后端不得各自实现；田赛按米 / 米-分制存储 raw_value。
- **秩序册**：`OrderbookService` 按时间排序输出全部赛程 + 组次道次名单 JSON，前端渲染预览与打印；导出文件名 `秩序册_{event}_{date}`。

### 7.6 阳光长跑异常检测（R18）

提交记录时按序执行规则，命中即写入 `run_anomaly` 并置 status=3：

| 规则 | 条件 | anomaly_type |
| --- | --- | :-: |
| 配速超阈 | avg_pace_s < pace_min_s 或 > pace_max_s | 1 |
| 打卡缺序 | checkpoint_seq 与路线 seq 不完全一致 / 乱序 | 2 |
| 里程超限 | distance_m > max_distance_m 或 < min_distance_m | 3 |
| 时间窗异常 | 起止时间不在任务有效期，或总时长与里程推算配速矛盾 | 4 |

正常记录 status=0 进入审核队列；管理员审核通过计入进度，驳回不计入；异常记录须人工处理（判定无效 / 恢复待审核）后才可进入审核。

### 7.7 体测评分与补测（R19）

- **录入与评分解耦**：录入仅写 `raw_value`（status=1 有效）；`FitnessScoreService` 按 `project_id + gender` 查标准表线性插值得分、定级、按权重求总分；标准调整后 `POST /api/admin/fitness/records/recalculate` 按项目 / 学期全量重算。
- **合格判定**：总分或任一关键项不合格 → 生成 `fitness_eligibility`（status=1 待审核）；管理员审核通过 / 不通过；补测成绩覆盖原成绩并重算。
- 批量导入同 7.4（每 500 行一事务、逐行回执）。

### 7.8 二维码（R20）

- `QrCodeService`：内容 `startline://verify?uid={userId}&term={term}&ts={ts}`；ZXing 生成 PNG 落盘 `uploads/qr/{userId}_{term}.png`；重复请求命中文件直接返回（生成 ≤1s，命中 ≤100ms）。
- 核验以数据库状态为准（核验接口回查用户与补测状态）；浏览器端缓存仅减少重复请求。

## 8. 安全实现

| 项 | 做法 |
| --- | --- |
| 密码存储 | 随机 salt + `SHA-256(salt + 明文)`，不存明文 |
| SQL 注入 | 全部 PreparedStatement，零字符串拼接 |
| 认证 | JSP 页面走 HttpSession（`loginUser`，HttpOnly Cookie）；JSON 接口兼容 JWT（见第 6 节）：短有效期 + 黑名单 + 状态双校验 |
| 授权 | `AuthFilter`（接口）/ `PageFilter`（页面）按路径与角色拦截：`/api/admin/**` → role=1；`/api/referee/**`、`/api/admin/fitness/records` → role=1 或 2；`/api/registrations`、`/api/run`、`/api/fitness/my|qr` → role=0；公开接口白名单放行 |
| 越权 | "我的"类查询 SQL 强制带 `user_id = 当前用户`；管理员代操作接口显式放行 |
| 上传 | 头像 / 封面 jpg/jpeg/png ≤ 2MB；导入 .xlsx ≤ 5MB；UUID 重命名，目录 `uploads/{avatar|cover|qr|import}` |
| 验证码 | 5 分钟有效、一次性；登录失败提示不区分用户名 / 密码错误 |

## 9. 缓存设计（F-43，R21）

基于 Caffeine 封装 `LocalCache`（TTL + 最大条目），**键定义集中在 `CacheKeys`，写后失效统一入口 `evict(key)`，禁止业务代码绕过**。

| 缓存键 | 内容 | 策略（局部性维度） | 失效时机 |
| --- | --- | --- | --- |
| `results:rank:{eventId}` | 成绩榜整页 | **空间局部性**：整页缓存，一次回源服务整个榜单请求 | TTL 60s（时间局部性）；成绩录入 / 修改后 `evict` |
| `fitness:my:{userId}:{term}` | 学生全部体测成绩聚合 | **空间局部性**：按学生聚合，一次缓存其全部项目数据，个人页一次命中 | TTL 300s；录入 / 重算 / 补测后 evict |
| `meet:publish:{eventId}` | 成绩公示 + 获奖公示 | 空间局部性：公示单整体缓存 | TTL 120s；成绩变更后 evict |
| `notices:list:{page}` | 公告列表页 | 时间局部性：高频读短 TTL | TTL 120s；发布 / 下线后 evict |
| `stats:{type}:{eventId}` | 图表聚合结果 | 时间局部性 | TTL 300s；相关写入后 evict |
| `auth:deny:{jti}` | 令牌黑名单 | 安全用途 | TTL = 令牌剩余有效期 |
| 文件缓存 | 体测二维码 PNG | 按 userId+term 一文件 | 覆盖生成时替换 |

一致性原则：缓存仅加速读、不作为数据源；所有写路径成功后同步 evict 对应键；验收含"写入后读"一致性用例。

## 10. 测试方案

- **单元测试 ≥ 20 条**（JUnit 5 + 本地 MySQL 测试库）：报名窗口与名额条件更新、状态机迁移、配速与排名重算、单位换算边界（59.99 / 60.00 / 3600）、评分标准线性插值、编排冲突检测、异常检测四规则、JWT 签发校验与黑名单。
- **集成测试 ≥ 10 条**：注册登录刷新、报名审核复核、签到、成绩公示、批量导入、跑步记录提交检测、体测录入重算、二维码、问卷、统计一致性。
- **关键专项测试**（M2 / M3 / M5 验收）：
  1. 500 并发抢 1 个名额 → 仅成功 1 单，signed_count 不为负；
  2. 1 万行导入 ≤ 60 秒，中途失败已提交批次不回滚错误行回执准确；
  3. 同一条报名重复审核 → 名额只释放一次；
  4. 成绩写入后榜单缓存失效且数据与数据库一致；
  5. 学生携带自身令牌调 `/api/admin/**` → 403；伪造他人 id 查报名 / 记录 → 无结果。

## 11. 本地运行

1. 执行 `resources/db.sql`（可重复执行）；`db.properties.example` → `db.properties` 填本机 MySQL（生产用环境变量注入）。
2. IDEA 打开 `backend`，Maven 导入后 `mvn package`；`target/api.war` 放入 Tomcat（Context path `/api`）。
3. 环境变量：`JWT_SECRET`（必填）、`DB_URL / DB_USER / DB_PASSWORD`（覆盖 db.properties）。
4. 自检：`http://localhost:8080/api/health` 返回服务名与时间；默认账号含管理员、裁判、学生各若干（db.sql 内置）。

## 12. 部署（F-45：Docker + 微信云流水线）

**Dockerfile（backend/）：**

```dockerfile
FROM tomcat:11-jdk17
ENV TZ=Asia/Shanghai JWT_SECRET=change-me DB_URL=jdbc:mysql://mysql:3306/startline
RUN rm -rf /usr/local/tomcat/webapps/*
COPY target/api.war /usr/local/tomcat/webapps/api.war
COPY db.sql /docker-entrypoint-initdb.d/db.sql
EXPOSE 8080
CMD ["catalina.sh", "run"]
```

**docker-compose.yml（本地验证）**：`mysql:8` + `api` 两服务，MySQL 挂载初始化脚本，api 依赖 mysql 健康检查。

**流水线（GitHub Actions → 微信云托管）：**

```
push main → 1) mvn test（单测）
          → 2) mvn package（构建 api.war）
          → 3) docker build + push（镜像仓库）
          → 4) 调用微信云托管部署接口（容器版本更新，注入 JWT_SECRET/DB_* 环境变量）
          → 5) 健康检查 GET /api/health，失败回滚上一版本
```

- 部署后必测：`/api/health`、登录、一个报名流程、二维码生成。
- JSP 页面与静态资源随 war 一起打包部署（无需独立前端构建）；README 记录部署步骤与默认账号。

## 13. 后端验收清单

**A. 工程与契约**
- [ ] `mvn package` 出 war、Docker 镜像构建成功、`/api/health` 通
- [ ] 统一响应与错误码（附录 C）全接口一致；401 / 403 语义正确
- [ ] `db.sql` 可重复执行；实体字段与接口小驼峰一一对应

**B. 认证与安全**
- [ ] 会话登录（HttpSession / JSESSIONID）与 JWT 签发 / 刷新 / 注销黑名单 / 改密失效链路完整；禁用账号立即失效
- [ ] 学生越权访问 admin / referee 接口 403；查他人数据为空
- [ ] 全部 PreparedStatement；密码加盐哈希；上传白名单与大小限制生效

**C. 核心规则**
- [ ] 报名五类校验 + 复核闭环；500 并发不超卖；占额与插入同事务；审核幂等、驳回释放一次
- [ ] 1 万行学生导入 ≤ 60 秒、逐行回执；体测 / 晋级导入复用同一导入框架
- [ ] 路跑成绩：完赛必须有芯片成绩；配速与排名正确；并列跳跃排名；修改后全量重算
- [ ] 长跑：四类异常检测命中准确；审核通过计入进度；异常处理闭环
- [ ] 运动会：编排无场地 / 时间冲突（非法编排拒绝保存）；晋级"前 N + 最好成绩"正确；单位换算与库内秒值一致；秩序册数据完整
- [ ] 体测：录入与评分解耦；标准调整重算正确；补测资格审核闭环；二维码生成 ≤ 1s、命中 ≤ 100ms
- [ ] 缓存：写后失效统一生效；榜单 / 公示 / 个人体测数据与数据库一致

**D. 支撑与部署**
- [ ] 在线人数统计、登录日志正常；统计接口口径与手写 SQL 一致
- [ ] 流水线提交后自动部署成功且健康检查通过；回滚机制可用

---

*本后端文档与《StartLine-前端文档》配套使用；接口契约以仓库 `docs/api.md` 为准，变更必须前后端同步。*
