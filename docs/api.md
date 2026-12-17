# StartLine API 契约

Base URL：`/api`（后端 war 部署后的 Context Path 为 `/api`，Servlet 路由注解不带 `/api` 前缀）

统一响应（`code = 0` 表示成功，非 0 表示业务失败）：

```json
{
  "code": 0,
  "msg": "ok",
  "data": {}
}
```

- 鉴权：登录成功后前端在请求头携带 `Authorization: Bearer <accessToken>`；会话过期返回 `code = 1002`（HTTP 401），无权限返回 `403`。
- 分页查询统一使用 `page`（从 1 开始）/`pageSize` 参数，返回 `{ list, total, page, pageSize }`。
- 标注 `blob` 的接口以二进制流返回（文件下载/导出），前端使用 `responseType: 'blob'`。
- 文件上传接口使用 `multipart/form-data`，字段名为 `file`。

## 错误码

| code | 含义 |
| --- | --- |
| 0 | 成功 |
| 1001 | 参数错误 |
| 1002 | 未认证或登录已过期 |
| 1003 | 权限不足 |
| 2001 | 业务规则不满足（名额已满、时间冲突等） |
| 2002 | 状态冲突 |
| 2003 | 数据不存在 |
| 3001 | 文件不合规 |
| 5000 | 系统异常 |

## 角色与主要状态

- 角色 `role`：`0` 学生、`1` 赛事管理员、`2` 裁判/检录员
- 赛事状态 `t_event.status`：`0` 草稿、`1` 已发布、`2` 已结束、`3` 已下架
- 报名状态 `t_registration.status`：`0` 待审核、`1` 已通过、`2` 已驳回、`3` 已取消
- 签到状态 `t_checkin.status`：`0` 未签到、`1` 已签到
- 成绩状态 `t_result.status`：`0` 未完赛、`1` 完赛、`2` 未出发
- 跑步记录状态 `t_run_record.status`：`0` 待审核、`1` 已通过、`2` 已驳回、`3` 异常

## 已实现

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/health` | 后端连通性与数据库连接检查，返回 `service`、`version`、`time`、`db`（UP/DOWN）与 `onlineUsers` |

## 认证（前端已封装，待后端接入）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/auth/captcha` | 获取图形验证码，返回 `{ captchaKey, image }` |
| POST | `/api/auth/login` | 登录，请求 `{ username, password, captchaKey, captchaCode }`，返回 `{ accessToken, refreshToken, user }` |
| POST | `/api/auth/refresh` | 刷新令牌 |
| POST | `/api/auth/logout` | 退出登录，清除 Session |
| POST | `/api/auth/register` | 学生注册 |
| GET | `/api/auth/me` | 当前登录用户信息 |
| PUT | `/api/auth/me` | 修改个人资料 |
| PUT | `/api/auth/password` | 修改密码 |
| POST | `/api/auth/avatar` | 上传头像（`file`） |

## 赛事与组别

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/events` | 赛事列表，支持关键词、状态与分页 |
| GET | `/api/events/{id}` | 赛事详情与组别名额 |
| POST | `/api/admin/events/save` | 新增/编辑赛事 |
| POST | `/api/admin/events/status` | 变更赛事状态（发布/结束/下架） |
| GET | `/api/admin/groups` | 某赛事下的组别列表（`eventId`） |
| POST | `/api/admin/groups/save` | 新增/编辑组别（距离、名额、性别限制） |
| POST | `/api/admin/groups/delete` | 删除组别 |

## 报名与审核

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/registrations` | 提交报名（后台校验名额、时间窗口、组别性别与资格） |
| GET | `/api/registrations/my` | 我的报名 |
| POST | `/api/registrations/{id}/cancel` | 取消报名 |
| GET | `/api/admin/registrations` | 报名审核列表 |
| POST | `/api/admin/registrations/{id}/review` | 审核通过/驳回 |
| POST | `/api/admin/registrations/recheck` | 审核后资格复核 |

## 检录与成绩

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/referee/checkin` | 一键检录签到核销（参赛号/学号） |
| GET | `/api/referee/checkins` | 某赛事签到/未签到名单 |
| POST | `/api/referee/results` | 路跑成绩录入 |
| GET | `/api/results/my` | 学生查询个人成绩 |
| GET | `/api/results` | 成绩榜（按组别/项目/关键词） |
| GET | `/api/results/export` | 导出成绩（blob） |

## 运动会管理

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/meet/items` | 比赛项目列表 |
| POST | `/api/admin/meet/items/save` | 新增/编辑比赛项目 |
| POST | `/api/admin/meet/items/delete` | 删除比赛项目 |
| GET | `/api/admin/meet/schedule` | 赛程列表 |
| POST | `/api/admin/meet/schedule/generate` | 自动生成赛程 |
| POST | `/api/admin/meet/schedule/save` | 保存赛程编排 |
| GET | `/api/admin/meet/orderbook` | 秩序册数据 |
| POST | `/api/meet/units/convert` | 成绩单位换算（秒 / `m'ss` / 米 / 厘米等） |
| GET | `/api/admin/meet/advancements` | 晋级名单 |
| POST | `/api/admin/meet/advancements/generate` | 按组内名次生成晋级名单 |
| POST | `/api/admin/meet/advancements/import` | 导入晋级名单（`file`） |
| POST | `/api/referee/meet/results` | 运动会成绩录入（含换算、名次、破纪录） |
| GET | `/api/meet/results` | 运动会成绩查询 |
| GET | `/api/meet/results/awards` | 获奖名单 |
| GET | `/api/meet/results/my` | 我的运动会成绩 |
| GET | `/api/meet/feedback` | 反馈列表 |
| POST | `/api/meet/feedback` | 提交反馈 |
| POST | `/api/admin/meet/feedback/{id}/reply` | 管理员回复反馈 |

## 阳光长跑

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/run/tasks` | 进行中的跑步任务 |
| POST | `/api/run/records` | 提交跑步记录 |
| GET | `/api/run/records/my` | 我的跑步记录 |
| GET | `/api/run/routes` | 路线与打卡点 |
| GET | `/api/admin/run/tasks` | 任务管理列表 |
| POST | `/api/admin/run/tasks/save` | 新增/编辑任务 |
| POST | `/api/admin/run/tasks/status` | 任务上下线 |
| GET | `/api/admin/run/routes` | 路线管理 |
| POST | `/api/admin/run/routes/save` | 新增/编辑路线 |
| POST | `/api/admin/run/checkpoints/save` | 新增/编辑打卡点 |
| GET | `/api/admin/run/records` | 跑步记录审核列表 |
| POST | `/api/admin/run/records/{id}/review` | 审核跑步记录 |
| GET | `/api/admin/run/anomalies` | 异常记录检测结果 |
| POST | `/api/admin/run/anomalies/{id}/handle` | 处理异常记录 |

## 体测管理

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/fitness/projects` | 体测项目列表 |
| POST | `/api/admin/fitness/projects/save` | 新增/编辑体测项目 |
| GET | `/api/admin/fitness/standards` | 评分标准 |
| POST | `/api/admin/fitness/standards/save` | 保存评分标准 |
| GET | `/api/admin/fitness/records` | 体测成绩列表 |
| POST | `/api/admin/fitness/records` | 录入体测成绩 |
| POST | `/api/admin/fitness/records/import` | 批量导入体测成绩（`file`） |
| POST | `/api/admin/fitness/records/recalculate` | 重算评分与等级 |
| GET | `/api/admin/fitness/eligibility` | 补测资格名单 |
| POST | `/api/admin/fitness/eligibility/review` | 补测资格审核 |
| GET | `/api/fitness/my` | 我的体测成绩 |
| GET | `/api/fitness/qr` | 体测成绩二维码（blob） |

## 内容运营

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/notices` | 公告通知列表 |
| POST | `/api/admin/notices/save` | 发布/编辑公告 |
| POST | `/api/admin/notices/status` | 公告上下架 |
| GET | `/api/surveys` | 问卷列表 |
| GET | `/api/surveys/{id}` | 问卷详情与题目 |
| POST | `/api/surveys/{id}/answers` | 提交问卷作答 |
| GET | `/api/admin/surveys` | 问卷管理列表 |
| GET | `/api/admin/surveys/{id}/stats` | 问卷统计结果 |

## 学生与组织架构

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/students` | 学生列表（筛选、分页） |
| POST | `/api/admin/students/save` | 新增/编辑学生 |
| POST | `/api/admin/students/status` | 启用/禁用学生账号 |
| POST | `/api/admin/students/import` | 批量导入学生（`file`） |
| GET | `/api/admin/students/import/template` | 下载导入模板（blob） |
| GET | `/api/admin/colleges` | 学院列表 |
| POST | `/api/admin/colleges/save` | 新增/编辑学院 |
| GET | `/api/admin/majors` | 专业列表 |
| POST | `/api/admin/majors/save` | 新增/编辑专业 |

## 数据统计

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/stats/overview` | 后台看板概览（赛事、报名、签到、长跑、体测） |
| GET | `/api/admin/stats` | 统计图表数据（按维度与时间范围） |

## 约定

- 接口实现遵循 `controller → service → dao` 分层，DAO 统一使用 `PreparedStatement` 防止 SQL 注入。
- 密码使用加盐 SHA-256 存储（`t_user.salt` + `t_user.password`），不存明文。
- 接口定下来后，前后端各写各的，不要互相等；变更先改本文件。
