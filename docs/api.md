# StartLine API 契约

Base URL：`/api`（后端 war 部署后的 Context Path 为 `/api`，Servlet 路由注解不带 `/api` 前缀）

JSP 页面与 JSON 接口部署在同一个 war 内（Context Path `/api`），无独立前端开发服务器与构建步骤；页面静态资源与接口统一使用 `${pageContext.request.contextPath}`（JS 中用 `SL.ctx()`）作为前缀，页面路由清单见《StartLine-前端文档》第 5 节与 `PageRoutes.java`。

## 统一约定

### 响应结构

所有 JSON 接口返回统一信封（`code = 0` 表示成功，非 0 表示业务失败）：

```json
{
  "code": 0,
  "msg": "ok",
  "data": {}
}
```

- 失败时 `msg` 为可直接展示的中文提示，`data` 为 `null`。
- 标注 `blob` 的接口成功时直接返回二进制流；失败时返回 JSON 信封并通过 HTTP 状态码/Content-Type 区分，前端会解析 blob 中的 JSON 并提示 `msg`。
- 时间统一使用 `yyyy-MM-dd HH:mm:ss`（日期字段为 `yyyy-MM-dd`）；同时兼容 ISO `yyyy-MM-dd'T'HH:mm:ss` 输入。
- 前端数值型 ID（如 `id`、`eventId`、`role`、`status`）在 `jsp/static/js` 中统一按 Number 处理。

### 分页

- 请求参数：`page`（从 1 开始，默认 1）、`size`（默认 10，最大 100；兼容旧参数 `pageSize`）。
- 分页响应 `data`：

```json
{
  "page": 1,
  "size": 10,
  "total": 0,
  "pages": 0,
  "list": []
}
```

- 非分页列表接口的 `data` 统一为 `{ list: [], total: n }`（前端 `SL.toList()` 兼容 `list/records/rows/items`）。

### 鉴权与权限

- **JSP 页面用 HttpSession 登录态**：`POST /auth/login` 成功后后端把用户写入 `session.loginUser`（含 `id / username / realName / role` 等），并返回 `Set-Cookie: JSESSIONID; Path=/api; HttpOnly`；页面请求由 `PageFilter` 按会话校验并转发 `/WEB-INF/views/**/*.jsp`；JSP 页面不保存、不发送令牌，JSON 请求由 `AuthFilter` 识别会话。
- **JWT 通道兼容保留**（供非浏览器客户端）：登录成功后可在请求头携带 `Authorization: Bearer <accessToken>`；access token 有效期 2 小时，refresh token 有效期 7 天；JWT HS256，密钥取环境变量 `JWT_SECRET`（未配置时使用本次启动随机密钥，重启后需重新登录）。
- `POST /auth/refresh` 会轮换令牌：旧 refreshToken 立即作废，返回新的 `accessToken`/`refreshToken`。JSP 前端不使用 refresh：接口返回 HTTP 401 或 `code = 1002` 时由 `api.js` 直接跳转 `${ctx}/login?redirect=…`。
- 退出登录使当前 HttpSession 失效，并把当前 accessToken 与请求体中的 `refreshToken` 加入黑名单；黑名单令牌再访问返回 401。
- 公开接口：`GET /health`、`GET /auth/public-key`、`/auth/captcha`、`/auth/login`、`/auth/register`、`/auth/refresh`、`GET /org/colleges`、`GET /org/majors`。公开接口如携带有效 Bearer 也会附带当前用户身份（不强制登录）。
- 角色权限：
  - `role = 0` 学生：可访问 `/registrations*`、`/run/*`、`/fitness/*`、`POST /meet/feedback`，以及登录可读的 `/events*`、`/results*`、`/meet/results*`、`/notices`、`/surveys*`。
  - `role = 1` 赛事管理员：可访问全部 `/admin/*`，以及 `/referee/*`。
  - `role = 2` 裁判/检录员：可访问 `/referee/*`，以及 `/admin/fitness/projects`、`/admin/fitness/standards`（GET）和 `/admin/fitness/records*`（GET/POST/导入/重算）。
- 未认证/令牌失效：HTTP 401 + `code = 1002`；权限不足：HTTP 403 + `code = 1003`。
- 密码传输使用 **RSA-OAEP-256** 加密：前端先取 `/auth/public-key`，把明文密码加密成 Base64 的 `encryptedPassword` 字段提交，网络中不出现明文密码；后端解密后再做盐值 SHA-256 校验与存储。滑块拼图验证码一次性使用、5 分钟过期；每次登录尝试无论成功失败都会消耗当前验证码。

### 错误码

| code | HTTP | 含义 |
| --- | --- | --- |
| 0 | 200 | 成功 |
| 1001 | 200 | 参数错误 / 请求方法不支持 |
| 1002 | 401 | 未认证或登录已过期、刷新令牌无效 |
| 1003 | 403 | 权限不足 |
| 2001 | 200 | 业务规则不满足（名额已满、时间窗口、重复报名以外的状态冲突等） |
| 2002 | 200 | 状态冲突（重复报名、重复审核、重复检录、重复打卡点顺序号等） |
| 2003 | 200 | 数据不存在 / 接口不存在 |
| 3001 | 200 | 文件不合规 |
| 5000 | 500 | 系统异常 |

### 角色与状态枚举

- 角色 `role`：`0` 学生、`1` 赛事管理员、`2` 裁判/检录员
- 赛事类型 `event.type`：`1` 路跑赛事、`2` 运动会、`3` 阳光长跑、`4` 体测活动
- 赛事状态 `event.status`：`0` 草稿、`1` 已发布、`2` 已结束、`3` 已下架
- 报名状态 `registration.status`：`0` 待审核、`1` 已通过、`2` 已驳回、`3` 已退赛/已取消、`4` 取消待审核
- 复核状态 `registration.recheckStatus`：`0` 未复核、`1` 通过、`2` 不通过（`recheckReason` 为原因）
- 检录状态 `checkin.status`：`0` 未签到、`1` 已签到；检录名单同时返回 `registrationStatus` 与 `checkinStatus`
- 路跑成绩状态 `result.status`：`0` 未完赛、`1` 完赛、`2` 弃赛/未出发
- 长跑记录状态 `runRecord.status`：`0` 待审核、`1` 已通过、`2` 已驳回、`3` 异常
- 长跑异常类型 `anomalyType`：`1` 配速异常、`2` 打卡点缺失/顺序错误、`3` 里程异常、`4` 非任务有效期；异常处理状态 `status`：`0` 待处理、`1` 已判定无效（对应记录被驳回）、`2` 已恢复待审核
- 体测记录状态 `fitnessRecord.status`：`1` 通过、`2` 需补测（不合格）、`3` 作废；成绩等级 `grade`：优秀/良好/及格/不及格
- 补测资格状态 `fitnessEligibility.status`：`0` 未申请、`1` 待审核、`2` 已通过、`3` 已驳回、`4` 已关闭（重测/重算成绩合格后自动关闭待审核的补测资格）；个人成绩接口同时返回 `eligibilityStatus`
- 运动会项目类型 `meetItem.type`：`0` 径赛、`1` 田赛；赛程 `resultStatus`：`0` 未录成绩、`1` 已录成绩
- 公告状态 `notice.status`：`0` 草稿、`1` 已发布；公告范围 `scope`：`0` 全校、`1` 指定学院（`collegeIds` 逗号分隔）
- 问卷状态 `survey.status`：`0` 草稿、`1` 进行中、`2` 已结束
- 反馈状态 `feedback.status`：`0` 待处理、`1` 已回复、`2` 已关闭

### 状态流转规则与状态变更记录（12/28）

后端 `BizStatus` 统一维护状态枚举与合法流转路径，非法跳转一律返回 `2002` 并提示「非法状态跳转：…不能从「X」变更为「Y」」：

- 报名 `REGISTRATION`：新建 → `0` 待审核；`0` → `1` 已通过 / `2` 已驳回 / `4` 取消待审核；`1` → `2` 已驳回（批量复核不通过）/ `4` 取消待审核（已检录或已有成绩时禁止申请取消）；`4` → `3` 已退赛（管理员同意取消） / `1` 已通过或 `0` 待审核（管理员驳回取消，恢复申请前状态）；`2` 已驳回、`3` 已取消 → `0` 待审核（重新提交）。
- 赛事 `EVENT`：新建 → `0` 草稿；`0` → `1` 已发布 / `3` 已下架；`1` → `2` 已结束 / `3` 已下架；已结束或已下架不可回退。
- 检录 `CHECKIN`：新建或 `0` 未签到 → `1` 已签到。
- 成绩 `RESULT`：新建或 `0` 未完赛 → `1` 完赛 / `2` 弃赛；`1` 与 `2` 之间允许修改后重算排名。

每次关键状态变更与业务数据写入（名额占用/释放、检录、成绩、排名重算）在**同一 JDBC 事务**内完成，并同步写入 `t_status_log`（`biz_type, biz_id, from_status, to_status, operator_id, reason, operate_time`），异常时整体回滚。其中检录与成绩日志的 `biz_id` 使用报名 ID，便于串联同一条状态链。

## 认证

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/auth/public-key` | 获取密码传输加密公钥，返回 `{ publicKey, algorithm: "RSA-OAEP-256" }`（`publicKey` 为 SPKI DER 的 Base64） |
| GET | `/api/auth/captcha` | 获取滑块拼图验证码，返回 `{ captchaKey, bgImage, pieceImage, bgWidth, bgHeight, pieceSize, pieceY }`（图片为 `data:image/png;base64,...`，目标横坐标不返回） |
| POST | `/api/auth/login` | 请求 `{ username, encryptedPassword, captchaKey, captchaX }`，`encryptedPassword` 为 RSA-OAEP-256 加密后的 Base64 密码，`captchaX` 为拼图块左边缘逻辑横坐标整数（范围 `0 ~ bgWidth - pieceSize`，后端允许 ±5 误差）；账号支持用户名或学号；返回 `{ accessToken, refreshToken, expiresIn, user }`，同时写入 HttpSession（`loginUser`）并返回 `Set-Cookie: JSESSIONID`（JSP 页面登录态） |
| POST | `/api/auth/refresh` | 请求 `{ refreshToken }`；返回 `{ accessToken, refreshToken, expiresIn, user }`，旧 refreshToken 失效 |
| POST | `/api/auth/logout` | 退出登录，请求体可带 `{ refreshToken }`；使当前 HttpSession 失效，并把当前 accessToken 与 refreshToken 加入黑名单 |
| POST | `/api/auth/register` | 学生注册。请求 `{ username, encryptedPassword, realName, studentNo, gender, collegeId, majorId, className, phone }`（密码同样用 RSA-OAEP-256 加密），返回用户信息（不含密码/盐） |
| GET | `/api/auth/me` | 当前登录用户信息（从 HttpSession 或 Bearer 令牌识别当前用户；含 `collegeName`、`majorName`，不含 `password`/`salt`） |
| PUT | `/api/auth/me` | 修改个人资料 `{ realName?, phone?, className? }`，返回最新用户信息 |
| PUT | `/api/auth/password` | 修改密码 `{ oldPassword, newPassword }`（新密码 6-32 位且不能与原密码相同） |
| POST | `/api/auth/avatar` | 上传头像（`multipart/form-data`，字段 `file`，仅图片，≤2MB），返回 `{ url }`，并同步更新用户头像 |

`user` 字段：`id, username, realName, studentNo, gender, collegeId, majorId, className, phone, avatar, role, status, lastLoginTime, createTime, collegeName, majorName`。

## 赛事与组别

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/events` | 赛事列表，支持 `keyword`、`type`、`status`、`page`、`size`，分页返回 |
| GET | `/api/events/{id}` | 赛事详情，返回 `{ event, groups }` |
| POST | `/api/admin/events/save` | 新增/编辑赛事（`name, type, description, location, signStart, signEnd, eventDate, cover, status`），`type` 仅允许 1-4 |
| POST | `/api/admin/events/status` | 变更赛事状态 `{ id, status }`（0 草稿 / 1 发布 / 2 结束 / 3 下架） |
| GET | `/api/admin/groups` | 某赛事下的组别列表（`eventId`） |
| POST | `/api/admin/groups/save` | 新增/编辑组别（`eventId, name, distanceKm, quota, fee, genderLimit, status`） |
| POST | `/api/admin/groups/delete` | 删除组别 `{ id }`（已有报名时禁止删除） |

## 公开组织架构

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/org/colleges` | 学院列表（公开，用于注册/个人资料下拉） |
| GET | `/api/org/majors` | 专业列表（公开，支持 `collegeId` 过滤） |

## 报名与审核

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/registrations` | 提交报名。请求 `{ eventId, groupId, emergencyName, emergencyPhone, clothesSize }`；校验赛事已发布、报名时间窗口、组别启用、性别限制、名额、重复报名（2002）；成功返回报名信息（含 `bibNo`、`registrationId`） |
| GET | `/api/registrations/my` | 我的报名（分页，支持 `status`），返回报名视图与赛事/组别名称 |
| POST | `/api/registrations/{id}/cancel` | 学生申请取消报名，请求 `{ reason }`（原因必填、≤200 字）；仅待审核/已通过可申请，已检录或已有成绩禁止申请；申请后状态变 `4` 取消待审核，不立即释放名额，写状态日志；审核通过后才变 `3` 并释放名额 |
| GET | `/api/registrations/{id}` | 报名详情＋状态变更时间线，返回 `{ registration, logs }`（仅本人） |
| GET | `/api/admin/registrations` | 报名审核列表（分页，支持 `eventId, groupId, status, keyword`） |
| GET | `/api/admin/registrations/{id}` | 管理员报名详情＋状态变更时间线，返回 `{ registration, logs }` |
| POST | `/api/admin/registrations/{id}/review` | 审核 `{ pass, remark }`；驳回必填 `remark`；通过后返回 `{ registration, recheck: { passed, reason }, passed, reason }`；非法跳转返回 `2002`；状态 `4` 的取消申请需走取消审核接口 |
| POST | `/api/admin/registrations/{id}/cancel-review` | 审核取消申请 `{ pass, remark }`；`pass=true` 同意取消（状态 `4→3` 并释放名额）；`pass=false` 驳回取消（`remark` 必填，状态恢复到申请前 `0/1`）；写状态日志 |
| GET | `/api/status-logs?bizType=&bizId=` | 状态变更记录时间线，`bizType` 为 `REGISTRATION / EVENT / CHECKIN / RESULT`，每条含 `fromLabel / toLabel / operatorName / reason / operateTime`；学生可查本人报名及其检录/成绩日志（无对应记录时返回空列表），裁判可查检录与成绩记录，管理员可查全部 |
| POST | `/api/admin/registrations/recheck` | 按赛事复核已通过报名 `{ eventId }`，返回 `{ total, passed, failed }`；报名审核页选择赛事后按钮才可点击，选择赛事即自动按该赛事筛选；结果提示共/通过/不通过条数 |

## 检录与成绩

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/referee/checkin` | 一键检录 `{ registrationId? , bibNo? , code? }`（支持参赛号/学号/报名 ID）；重复检录返回 2001 |
| GET | `/api/referee/checkins` | 检录名单（`eventId`，支持 `keyword`、`status`），返回 `list` 含 `registrationStatus`、`checkinStatus` |
| POST | `/api/referee/results` | 路跑成绩录入 `{ registrationId, gunTime, chipTime }`（支持秒数或 `H:mm:ss`/`m'ss` 文本），重算排名与配速，返回 `{ id, paceSeconds, rankOverall, rankGroup, ... }` |
| GET | `/api/results` | 成绩榜（支持 `eventId, groupId, keyword`），非分页 `list` |
| GET | `/api/results/my` | 学生个人成绩 |
| GET | `/api/results/export?eventId=` | 导出成绩 CSV（blob，UTF-8 BOM，仅管理员） |

## 运动会管理

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/meet/items` | 比赛项目列表（`eventId` 过滤）；项目字段 `id, eventId, name, type(0 径赛/1 田赛), distanceOrSpec, genderScope, topN, byBestScore` |
| POST | `/api/admin/meet/items/save` | 新增/编辑比赛项目（`topN` 1-20） |
| POST | `/api/admin/meet/items/delete` | 删除比赛项目 `{ id }`（已有赛程不可删） |
| GET | `/api/admin/meet/schedule` | 赛程列表（`eventId, itemId`），返回含项目/学生/成绩信息的赛程视图 |
| POST | `/api/admin/meet/schedule/generate` | 自动编排赛程 `{ eventId, heatSize? }` |
| POST | `/api/admin/meet/schedule/save` | 保存赛程编排（数组或 `{ eventId, list }`，含冲突校验） |
| GET | `/api/admin/meet/orderbook` | 秩序册数据（`eventId`） |
| POST | `/api/meet/units/convert` | 成绩单位换算 `{ value, unit }` 或 `{ text }`，支持秒 / `m'ss` / `H:mm:ss` / 米 / 厘米 |
| GET | `/api/admin/meet/advancements` | 晋级名单（`eventId, itemId`） |
| POST | `/api/admin/meet/advancements/generate` | 按组内名次生成晋级名单 `{ eventId, itemId, topN? }` |
| POST | `/api/admin/meet/advancements/import` | 导入晋级名单（`multipart/form-data`：`file` + `eventId` + `itemId`；表头：学号/姓名/组次/名次/成绩），返回 `{ total, success, failures, count }` |
| POST | `/api/referee/meet/results` | 运动会成绩录入 `{ scheduleId / registrationId?, rawScore 或 scoreText, remark? }`，完成单位换算、名次计算与破纪录判定，返回 `{ converted, rank, recordBroken }` |
| GET | `/api/meet/results` | 运动会成绩查询（`eventId, itemId, keyword`），非分页 `list` |
| GET | `/api/meet/results/awards` | 获奖名单（按项目 `topN` 过滤，标注冠军/亚军/季军/破纪录） |
| GET | `/api/meet/results/my` | 我的运动会成绩 |
| GET | `/api/meet/feedback` | 反馈列表（管理员，`eventId, status` 过滤） |
| POST | `/api/meet/feedback` | 学生提交反馈 `{ eventId, content, contact? }` |
| POST | `/api/admin/meet/feedback/{id}/reply` | 管理员回复 `{ reply }` |

## 阳光长跑

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/run/tasks` | 进行中的跑步任务（学生） |
| GET | `/api/run/routes` | 路线与打卡点（学生，`taskId?`） |
| POST | `/api/run/records` | 学生提交跑步记录。请求 `{ taskId, routeId, startTime, endTime, distanceM, checkpointIds: [] }`；后端计算用时/配速，检测异常类型 1-4，异常时记录 `status = 3` 并自动生成异常单 |
| GET | `/api/run/records/my` | 我的跑步记录（`status` 过滤） |
| GET | `/api/admin/run/tasks` | 任务管理列表 |
| POST | `/api/admin/run/tasks/save` | 新增/编辑任务（`term, name, startDate, endDate, requiredTimes, minDistanceM, maxDistanceM, paceMinS, paceMaxS, status`） |
| POST | `/api/admin/run/tasks/status` | 任务上下线 `{ id, status }` |
| GET | `/api/admin/run/routes` | 路线管理列表（含打卡点数量） |
| POST | `/api/admin/run/routes/save` | 新增/编辑路线（`name, distanceM, status`） |
| POST | `/api/admin/run/checkpoints/save` | 新增/编辑打卡点（`routeId, seq, name, longitude, latitude, status`；同路线顺序号唯一） |
| GET | `/api/admin/run/records` | 跑步记录审核列表（`status, taskId, routeId, keyword`，分页） |
| POST | `/api/admin/run/records/{id}/review` | 审核 `{ pass, remark }`（驳回必填原因） |
| GET | `/api/admin/run/anomalies` | 异常记录列表（`type, status, eventId?` 过滤） |
| POST | `/api/admin/run/anomalies/{id}/handle` | 处理异常 `{ status, remark? }`：`1` 判定无效（记录置为已驳回），`2` 恢复待审核（记录回到待审核）；记录处理人/时间/备注 |

## 体测管理

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/fitness/projects` | 体测项目列表（`keyword`）；项目字段 `id, name, unit, weight` |
| POST | `/api/admin/fitness/projects/save` | 新增/编辑体测项目（`name, unit, weight > 0`） |
| GET | `/api/admin/fitness/standards` | 评分标准（`projectId, gender`） |
| POST | `/api/admin/fitness/standards/save` | 保存评分标准（`projectId, gender, thresholdMin, thresholdMax, score 0-100`；区间不可重叠） |
| GET | `/api/admin/fitness/records` | 体测成绩列表（`projectId, term, status, keyword`，分页） |
| POST | `/api/admin/fitness/records` | 单条录入成绩 `{ userId, projectId, term, rawValue, testDate? }`，按性别与标准换算，返回 `{ score, grade, pass, ...记录 }` 并同步补测资格 |
| POST | `/api/admin/fitness/records/import` | 批量导入（`multipart/form-data`：`file` + `projectId` + `term`；表头：学号/原始值），返回 `{ total, success, failures }` |
| POST | `/api/admin/fitness/records/recalculate` | 按现有标准重算评分/等级/补测资格（可选 `projectId`），返回 `{ updated }` |
| GET | `/api/admin/fitness/eligibility` | 补测资格名单（`term, status, keyword`） |
| POST | `/api/admin/fitness/eligibility/review` | 补测资格审核 `{ id, pass, remark? }` |
| GET | `/api/fitness/my` | 我的体测成绩（`term` 默认当前学期），返回 `{ term, items, records, totalScore（加权平均）, eligibility, eligibilityStatus }` |
| GET | `/api/fitness/qr` | 体测成绩二维码（blob，PNG；`term?`） |

评分规则：按项目 + 性别匹配 `[thresholdMin, thresholdMax]` 命中的标准得 `score`；`>=90` 优秀、`>=80` 良好、`>=60` 及格，否则不及格；不合格记录状态记为 `2`（需补测）并自动生成待审核补测资格。

## 内容运营

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/notices` | 公告列表（登录可见，支持 `keyword`、分页） |
| POST | `/api/admin/notices/save` | 发布/编辑公告（`title, content, scope, collegeIds, status, publishTime?`） |
| POST | `/api/admin/notices/status` | 公告上下架 `{ id, status }` |
| GET | `/api/surveys` | 问卷列表（登录可见，分页，不含题目） |
| GET | `/api/surveys/{id}` | 问卷详情与题目 `questions: [{ id, title, type(single/multiple/text), options[] }]` |
| POST | `/api/surveys/{id}/answers` | 提交问卷作答 `{ answers: { questionId: value } }`；每人每问卷仅一次 |
| GET | `/api/admin/surveys` | 问卷管理列表（含 `questionCount`） |
| GET | `/api/admin/surveys/{id}/stats` | 问卷统计（回收份数与每题选项分布） |

- 报名时间必须满足：报名开始 < 报名截止，报名截止不能晚于比赛日期；比赛日期、报名开始日期、报名截止日期都不能早于今天（新建与编辑均校验）
- 后端校验（`EventServiceImpl` 和 `RegistrationServiceImpl` 双重拦截）：
  - 保存赛事时 `signStart`、`signEnd`、`eventDate` 三个日期都不能早于今天
  - 保存赛事时 `signEnd.toLocalDate()` 不能晚于 `eventDate`
  - 发布赛事时比赛日期已过或被拒绝，且必须至少有一个启用状态的报名组别
  - 赛事管理的新建/编辑弹窗可直接维护报名组别（新增、修改已有组别），提供“保存草稿”“保存并发布”；列表中的“发布”也会打开该弹窗，避免忘记配置组别
  - 提交报名时比赛日期已过或已到直接返回 2001，即使赛事仍是已发布状态
- 前端详情页 `event-detail.js` 的 `registrationState()` 同时判断赛事状态、报名开始/截止时间、比赛日期，未开放时禁用组别选择和提交按钮并显示原因
- 管理员赛事弹窗使用浏览器 datetime-local 原生校验 + 自定义提示：报名开始/截止/比赛日期不能早于今天，报名开始必须早于报名截止，报名截止不能晚于比赛日期

## 角色管理与组织架构（管理端）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/roles` | 角色账号列表（`keyword, role, status, collegeId, majorId`，分页）；返回 `role` 0 学生 / 1 管理员 / 2 裁判录入员 |
| POST | `/api/admin/roles/save` | 新增/编辑账号；`{ id?, username, realName, role, gender?, studentNo?, collegeId?, majorId?, className?, phone? }`；系统只保留一个管理员（role=1）：不能新增管理员、不能将其他账号改为管理员；学生角色必填学号/学院/专业/班级/手机号，其他角色选填；新增默认密码 `123456`；禁止修改当前登录账号角色、禁止使系统失去最后一个启用管理员 |
| POST | `/api/admin/roles/status` | 启用/禁用账号 `{ id, status(0/1) }`；不能禁用当前登录账号或最后一个启用管理员 |

原学生列表接口 `/api/admin/students` 保留兼容，不再作为后台页面入口。

## 学生与组织架构（管理端，兼容接口）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/students` | 学生列表（`keyword, collegeId, majorId, status`，分页） |
| POST | `/api/admin/students/save` | 新增/编辑学生；新增时若未提供密码使用默认初始密码 `123456`，响应返回 `defaultPassword` |
| POST | `/api/admin/students/status` | 启用/禁用学生账号 `{ id, status(0/1) }` |
| POST | `/api/admin/students/import` | 批量导入学生（`multipart/form-data`，字段 `file`；表头：学号/姓名/性别/学院/专业/班级/手机号/账号，支持 xlsx/csv），返回 `{ total, success, failures: [{ row, reason }] }` |
| GET | `/api/admin/students/import/template` | 下载导入模板（blob，xlsx） |
| GET | `/api/admin/colleges` | 学院列表（分页/全部，支持 `keyword`） |
| POST | `/api/admin/colleges/save` | 新增/编辑学院 `{ id?, name, code, status }` |
| POST | `/api/admin/colleges/delete` | 删除学院 `{ id }`；学院下存在专业、账号或被公告范围引用时返回 2001，请改为停用 |
| GET | `/api/admin/majors` | 专业列表（支持 `collegeId`、`keyword`） |
| POST | `/api/admin/majors/save` | 新增/编辑专业 `{ id?, collegeId, name, code, status }` |
| POST | `/api/admin/majors/delete` | 删除专业 `{ id }`；专业下存在账号时返回 2001，请改为停用 |

## 数据统计

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/stats/overview` | 后台看板概览：`activeEventCount, registrationTotal, checkinTotal, runRecordTotal, fitnessRecordTotal` 等统计 |
| GET | `/api/admin/stats` | 图表数据（`type = registration/registrationStatus/checkin/run/fitness/survey`，可选 `eventId`），返回 `{ type, categories, values }` |

## 头像上传与文件受控访问（W3-02，Servlet Part API）

> 项目不设通用“文件中心/通用文件上传”页面与接口；文件上传以个人中心头像为主入口，后端保留受控预览、下载与删除能力用于 W3-02 验收。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/auth/avatar` | `multipart/form-data`，字段 `file`；**严格白名单**仅允许 `.jpg/.jpeg/.png` 且 客户端 MIME 必须为 `image/jpeg`（jpg/jpeg）或 `image/png`（png），扩展名与 MIME 必须一致；校验文件头 → `ImageIO` 解析真实图片（宽高 ≤4096、像素 ≤1600 万）→ 重新编码剥离附加内容 → 超过 2MB 拒绝；UUID 重命名落盘至 `uploads/yyyy-MM-dd/`，数据库只存相对路径；同步更新 `t_user.avatar` 为 `/files/{id}/preview`，并删除被替换旧头像记录与磁盘文件；返回 `{ url, avatar, id, ... }` |
| GET | `/files/{id}` | 文件元数据（校验登录与访问权限） |
| GET | `/files/{id}/preview` | 图片在线预览（`Content-Disposition: inline`，仅上传人/管理员；<img> 请求自动携带 Session Cookie） |
| GET | `/files/{id}/download` | 受控下载（`Content-Disposition: attachment`，UTF-8 文件名）；未登录 `401`，非上传人且非管理员 `403` |
| DELETE | `/files/{id}` | 删除记录并同步删除磁盘文件；删除头像文件时清空 `t_user.avatar`；仅上传人/管理员 |

上传根目录由系统属性 `startline.upload.dir` 或环境变量 `STARTLINE_UPLOAD_DIR` 指定，默认工作目录下 `uploads/`；数据库 `t_file.relative_path` 只保存相对路径，不写死绝对路径。头像不合规统一返回 `code=3001`（空文件、类型不在白名单、MIME 与扩展名不一致、文件头不符、图片无法解析、尺寸超限、大小超限、路径非法）。

健康检查：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/health` | 返回 `service, version, time, db(UP/DOWN), onlineUsers` |

## 联调数据与持久化

- 后端使用 HikariCP 连接 MySQL 8.0（`backend/src/main/resources/db.properties`），通过 `controller → service → dao` 分层与 `PreparedStatement` 读写 `t_*` 数据表；`db.properties` 不提交 Git，仅提交 `db.properties.example`。
- 数据库结构见 `db/startline.sql`：包含赛事、组别、报名、检录、成绩、阳光长跑、运动会、体测、内容运营等业务表，每张业务表至少 5 条初始数据，脚本可在 MySQL 8.0 重复执行。
- 演示账号（密码均为 `123456`）：`admin`（管理员）、`referee`（裁判/检录员）、学生 `20250101`~`20250104`。
- 已完成联调的模块：认证与权限（W2-01）、赛事/组别与学生管理（W2-02）、在线报名与审核（W2-03）、检录签到与路跑成绩（W2-04）；其余模块接口按本契约继续实现。

## 约定

- 接口变更先改本文件，再同步前后端。
- 统一使用 `PreparedStatement` 防 SQL 注入（数据库层），密码不存明文。
