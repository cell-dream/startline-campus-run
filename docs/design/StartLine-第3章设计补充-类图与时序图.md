# StartLine 第 3 章设计补充：类图与时序图（第 2 周）

> 对应第 2 周任务 W2-06；图 3.3.1 与图 3.4.1—3.4.3 与仓库 `backend/src/main/java/com/startline/api` 的实际代码包保持一致。

## 3.2 数据库设计补充

- `t_registration` 新增 `recheck_status`（0 未复核 / 1 复核通过 / 2 复核不通过）和 `recheck_reason`（复核不通过原因）字段，`db/startline.sql` 已同步。
- 数据库脚本可在 MySQL 8.0 重复执行，业务表均至少 5 条初始数据。
- 报名提交、取消、审核、复核、检录核销、成绩录入与排名重算均在 JDBC `Connection` 事务中执行，失败时 `rollback`。

## 3.3 包图与类图

![图 3.3.1 后端核心模块类图](assets/w2/class-diagram.png)

**图 3.3.1 后端核心模块类图**

后端按 `controller / service / dao / util / filter / common` 分层：Controller 继承 `BaseApiServlet` 统一路由与异常兜底；Service 负责参数二次校验、业务规则与事务边界；DAO 统一通过 `Sql` 工具使用 `PreparedStatement` 访问 MySQL；`AuthFilter` 校验 JWT 并回查数据库中的角色和账号状态。

## 3.4 时序图

### 3.4.1 用户登录（滑块验证码 + RSA-OAEP-256 + JWT）

![图 3.4.1 用户登录时序图](assets/w2/seq-login.png)

**图 3.4.1 用户登录时序图**

前端先取 RSA 公钥与滑块验证码，用 WebCrypto 加密密码后提交 `encryptedPassword`、`captchaKey`、`captchaX`；后端一次性校验滑块并返回 2001 业务提示（验证码过期/拼图失败/账号密码错误），验证通过后解密密码、校验盐值 SHA-256 哈希并签发 accessToken / refreshToken。

### 3.4.2 报名提交与管理员审核（含事务与资格复核）

![图 3.4.2 报名提交与审核时序图](assets/w2/seq-register.png)

**图 3.4.2 报名提交与审核时序图**

`RegistrationService` 在事务内先用条件 `UPDATE t_event_group SET signed_count = signed_count + 1 WHERE ... signed_count < quota` 占用名额，再插入报名记录并生成唯一参赛号；名额已满返回 2001、重复报名返回 2002，异常统一回滚。审核通过后自动执行资格复核（账号状态、学院专业、性别限制），复核不通过自动驳回并释放名额。

### 3.4.3 路跑成绩录入与排名重算

![图 3.4.3 路跑成绩录入与排名重算时序图](assets/w2/seq-result.png)

**图 3.4.3 路跑成绩录入与排名重算时序图**

裁判提交枪声/芯片成绩后，后端校验报名已审核通过且赛事类型为路跑，按 `chipTime / distanceKm` 计算配速并 upsert `t_result`；随后在事务内按 `chip_time` 全量重算总排名与组别排名（并列同名次、后续名次跳跃），学生端通过 `GET /results` 查询成绩榜。
