# DormCare · 学生宿舍报修系统

> 基于 Vue 3 + Spring MVC + MyBatis 的宿舍报修系统，已打通“学生报修 → 管理员派单 → 维修员处理 → 学生评价”闭环，并包含图片附件、站内通知与 SLA 提醒、楼栋房间管理、用户管理和操作审计。

DormCare 面向高校学生宿舍场景：学生在线提交故障报修并跟踪进度，管理员统一查看工单、分配维修人员和处理异常工单，维修员记录处理过程与维修结果，学生在完工后评价服务。

![DormCare 登录页](docs/screenshots/login.png)

![DormCare 工作台](docs/screenshots/dashboard.png)

---

## 1. 当前功能范围

### 1.1 已实现功能

| 角色 | 已实现功能 |
| --- | --- |
| 学生（STUDENT） | 学号自助注册、提交找回密码申请、提交报修及最多 5 张 JPEG/PNG 图片、查看本人通知与工单进度、取消未受理工单、评价已完成工单、本地规则辅助分类与描述整理 |
| 维修员（WORKER） | 查看分配给自己的工单及历史、收到新派单通知、记录处理进度/结果、查看处理记录与评价、收到 SLA 超时提醒 |
| 管理员（ADMIN） | 工单分配/改派/取消、状态筛选与统计；新增楼栋房间管理、用户资料/角色/密码管理、分类管理、审计日志；接收未派单和超时处理提醒 |
| 公共能力 | JWT 权限校验、通知铃铛与 30 秒未读轮询、服务端图片解码/压缩及授权读取、每分钟 SLA 扫描、生命周期操作审计 |

### 1.2 本轮修复内容

本次修复针对上一轮评审发现的问题：

- `@PreAuthorize` 权限不足会返回 500，现在统一返回 HTTP 403；
- 维修员列表原先过滤掉已完成工单，现在可查看自己的完整历史工单，统计数字与列表一致；
- 管理员新增/改名/停用的报修分类会实时反映到学生报修表单和筛选下拉框，后端会校验分类必须存在且启用；
- 被工单使用的分类不能直接删除（避免历史数据断档），改名会同步历史工单的分类名称；未被使用的分类可以删除；
- 管理员分配/改派/取消按钮按工单状态显示，不再对已完成工单展示无效操作；
- “处理中”的工单不允许改派，避免状态回退和原维修员权限丢失；
- 学生可取消自己尚未被受理的工单；管理员可取消未完工工单；新增“已取消”统计；
- 评价内容、维修说明、分配备注、用户账号/密码、分类名称等补齐长度与必填校验；
- 重复账号/重复分类返回 409；超长评价、空维修说明、非法评分返回 400；
- 用户列表不再返回 `password` 字段（即使值为 null）；
- 管理员不能停用当前登录账号；
- 报修附件只允许真实 JPEG/PNG 图片，单张原文件不超过 5 MB、每单最多 5 张；服务端重新编码并存于非公开目录，读取需通过工单权限校验；
- 登录页提供学生注册和找回密码申请；找回申请通过学号、姓名、注册手机号做公开接口匹配，并向管理员站内通知人工核验，管理员随后可在用户管理中重置密码；
- 增加站内通知及未读数；SLA 扫描周期为 1 分钟，未派单 2 小时、派单未开始 4 小时、处理中 24 小时后提醒并按工单去重；
- 管理员可维护楼栋、房间及用户资料/角色/密码；已有工单使用的房间只能停用，不能改楼栋或房间号；
- 工单流转、用户、分类、楼栋和房间的关键管理操作会写入审计事件；
- 工作台、侧边栏、顶栏、登录页的“第一阶段/待开发”文案与当前功能对齐，顶栏标题随当前页面变化；
- 响应式侧栏修复：窗口宽度为 641-1180px（常见于笔记本缩放、窄窗口或分屏）时，左侧导航栏自动收为 78px 图标栏并保持可见，不再被隐藏；≤640px 时才切换为抽屉导航，工作台首屏在 ≤860px 时隐藏装饰插画，避免横向溢出；
- README、接口示例、截图同步更新；
- 修复本地主数据库中的楼栋名称乱码和一条损坏的旧测试工单，按 SQL 种子重新初始化（见第 12 节）；
- 后端单元测试共 29 个，并配置 Surefire 以兼容 JDK 17+ 上 Mockito 的 self-attach。

### 1.3 后续迭代方向

以下功能不在当前版本范围内，属于后续迭代项：

- 服务端分页/全文搜索（当前列表接口返回全部数据，分页、筛选在前端完成，适合课程演示规模）；
- 更细的工单状态（如“已接单”）与维修员拒单/退回流转；
- 邮件/短信/浏览器推送等跨站外通知渠道。

> 关于宿舍归属：当前业务规则允许学生为任意已启用的宿舍房间报修，没有强制限制为“本人房间”。种子数据中也存在同一学生为同楼不同房间报修的情况。如果设计要求“学生只能给本人所在房间报修”，需要在管理员用户资料中维护学生的房间，并在后端补充归属校验；这属于业务规则调整，当前版本保留为可代报修的设计。

---

## 2. 技术栈

| 层次 | 技术选型 |
| --- | --- |
| 后端框架 | Spring Boot 3.4.6（Spring MVC）、Spring Security 6.4.6、Bean Validation |
| 持久层 | 原生 MyBatis（`mybatis-spring-boot-starter` 3.0.4，未使用 MyBatis-Plus）、XML Mapper |
| 数据库 | MySQL 8（本机验证版本 8.0.46），HikariCP 连接池 |
| 认证 | JWT（JJWT 0.12.6），密码使用 BCrypt 存储 |
| 构建与测试 | Maven 3.9+，Java 17 语言级别，JUnit 5 + Mockito |
| 前端 | Vue 3.5、Vue Router 4.6、Pinia 2.3、Element Plus 2.14、Axios、Vite 6.4 |
| 运行环境 | Windows 11、Node.js 24、PowerShell 5.1+ |

前端实际安装版本由 `frontend/package-lock.json` 锁定。Element Plus 采用整包引入，以换取更简单的维护方式；后续可改为按需引入以减小打包体积。

---

## 3. 界面预览

| 工单管理（管理员） | 管理员控制台 |
| --- | --- |
| ![工单管理-管理员](docs/screenshots/repairs-admin.png) | ![管理员控制台](docs/screenshots/admin-console.png) |

| 工单管理（学生） | 维修员查看完工评价 |
| --- | --- |
| ![工单管理-学生](docs/screenshots/repairs-student.png) | ![维修员查看评价](docs/screenshots/repair-detail-worker.png) |

| 登录页（1366×768） | 工作台（移动端） |
| --- | --- |
| ![登录页 1366](docs/screenshots/login-laptop.png) | ![工作台移动端](docs/screenshots/dashboard-mobile.png) |

| 登录页（移动端） |
| --- |
| ![登录页移动端](docs/screenshots/login-mobile.png) |

---

## 4. 快速开始

### 4.1 环境要求

- Windows 10/11，PowerShell 5.1 及以上；
- JDK 17 及以上，Maven 3.9 及以上；
- Node.js 18 及以上（建议 20/24 LTS），npm 9 及以上；
- MySQL 8.0 已安装（项目独立实例需要本机存在 `mysqld.exe`，不会动原有的 3306 MySQL 服务）。

当前工作区已经初始化好项目独立的 MySQL 实例：**端口 3307**、数据库 `dorm_repair` 已创建，包含全部业务表与种子数据。数据位于 `.local/mysql/data`（被 Git 忽略）。如果实例没有运行（例如电脑重启后），执行启动脚本即可，不需要重新建库。

### 4.2 推荐：一键启动

在项目根目录执行：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start-all.ps1
```

脚本会：

1. 如果 3307 端口没有监听，就启动项目独立的 MySQL 实例；
2. 如果 8080 端口没有监听，在新 PowerShell 窗口启动后端（`mvn spring-boot:run`）；
3. 如果 5173 端口没有监听，在新 PowerShell 窗口启动前端（`npm run dev`）；
4. 等待端口就绪后打印访问地址和演示账号。

启动完成后访问：

- 前端：<http://127.0.0.1:5173>
- 后端：<http://127.0.0.1:8080>
- 健康检查：<http://127.0.0.1:8080/api/health>

关闭后端、前端窗口即可停止它们；MySQL 用下面的脚本停止：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\stop-local-mysql.ps1
```

如果 PowerShell 提示禁止运行脚本，请保留命令中的 `-ExecutionPolicy Bypass` 参数，或执行 `Set-ExecutionPolicy -Scope Process Bypass` 后重试。

### 4.3 手动启动（三个终端）

```powershell
# 终端 1：启动项目独立的 MySQL（已运行时该命令会直接返回）
powershell -ExecutionPolicy Bypass -File .\scripts\start-local-mysql.ps1

# 终端 2：启动后端
powershell -ExecutionPolicy Bypass -File .\scripts\start-backend.ps1

# 终端 3：启动前端（首次会自动 npm install）
powershell -ExecutionPolicy Bypass -File .\scripts\start-frontend.ps1
```

也可以直接使用原始命令：

```powershell
cd backend
mvn spring-boot:run

cd frontend
npm install
npm run dev
```

> 前端开发服务器固定使用 `127.0.0.1:5173`，后端固定使用 `8080`；端口被占用时请先释放端口，或参考第 10 节修改配置。

### 4.4 全新环境：初始化本地 MySQL

如果删除了 `.local` 目录、重新克隆了仓库，或第一次在另一台电脑上运行：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\setup-local-mysql.ps1
```

该脚本会：

- 在 `.local\mysql\data` 初始化一个独立的 MySQL 数据目录（**不会修改 3306 的系统 MySQL 服务**）；
- 启动实例并在 `127.0.0.1:3307` 上监听；
- 执行 `sql/create_app_user.sql` 与 `sql/dorm_repair.sql`，创建全部表和种子数据；
- 创建应用账号 `dorm_app`（只拥有 `dorm_repair` 库权限）；
- 设置本地 root 密码并把密码保存到 `.local\mysql\root-password.txt`；
- 验证应用账号能查询到种子用户。

脚本可重复执行，已存在的表和数据不会被覆盖。**升级已有数据库时也可以重新执行本脚本**，它会补建新增的表并写入缺失的种子数据，不会清空已有业务数据。

> 要求本机已安装 MySQL 8。脚本会自动探测 `C:\Program Files\MySQL\MySQL Server *`；如果 MySQL 安装在其他位置，请使用 `-MySqlBaseDir 'D:\MySQL\MySQL Server 8.0'` 指定。首次初始化后，`start-local-mysql.ps1` 也可以自动探测。

### 4.5 改用已有 MySQL（可选）

如果你想使用本机 3306 端口上已有的 MySQL 服务，也可以不启用项目独立实例。

1. 登录已有 MySQL，执行建库/升级脚本（路径按实际调整）：

   ```powershell
   mysql -h 127.0.0.1 -P 3306 -u root -p < .\sql\dorm_repair.sql
   ```

2. 可选：创建应用专用账号。`sql\create_app_user.sql` 中的默认密码与本地配置一致，请按需修改。

   ```powershell
   mysql -h 127.0.0.1 -P 3306 -u root -p < .\sql\create_app_user.sql
   ```

3. 在**启动后端的同一个终端**设置连接信息后启动：

   ```powershell
   $env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/dorm_repair?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true'
   $env:DB_USERNAME = 'dorm_app'
   $env:DB_PASSWORD = 'DormRepair@3307'   # 改成你实际的密码
   powershell -ExecutionPolicy Bypass -File .\scripts\start-backend.ps1
   ```

   也可以直接使用已有 MySQL 的 root 或其它具备权限的账号（修改 `DB_USERNAME`、`DB_PASSWORD` 即可）。

> `start-all.ps1` 以项目独立实例（3307）为前提；使用已有 MySQL 时，请分别启动后端和前端。
> 执行 SQL 或 `source` 导入时请使用 UTF-8 客户端（例如 `mysql --default-character-set=utf8mb4`），避免中文楼栋名称等数据出现乱码。

### 4.6 构建与测试

```powershell
# 后端单元测试（29 个）+ 打包
cd backend
mvn test
mvn package

# 前端生产构建
cd frontend
npm run build
```

后端单元测试覆盖 JWT、权限异常映射、工单提交/分类校验、派单/改派/取消/处理规则、评价、分类管理和重复键处理等场景。Maven Surefire 已配置 `-Djdk.attach.allowAttachSelf=true`，用于兼容 JDK 17+ 上 Mockito 的 self-attach。

---

## 5. 演示账号

| 角色 | 账号 | 密码 | 姓名 | 宿舍 / 房间 |
| --- | --- | --- | --- | --- |
| 管理员（ADMIN） | `admin` | `admin123` | 张老师 | — |
| 学生（STUDENT） | `20241001` | `123456` | 林晓雨 | 1号楼 203 |
| 学生（STUDENT） | `20241002` | `123456` | 陈浩 | 2号楼 508 |
| 维修员（WORKER） | `W1001` | `123456` | 周师傅 | — |
| 维修员（WORKER） | `W1002` | `123456` | 李师傅 | — |

- 登录页的“演示账号”区域可以点击卡片一键填入：管理员、学生 `20241001`、维修员 `W1001`；其他账号手动输入即可。
- 这些账号与密码仅用于课程演示，**部署到公网或正式环境前必须修改/删除**。
- 数据库字段 `status` 为 0 的账号会被拒绝登录，提示“账号已被停用，请联系管理员”。
- 管理员在“管理员控制台”新建的用户需要至少 6 位密码，创建后可立即登录。

---

## 6. 登录与权限

### 6.1 登录页

- 账号输入（学号 / 工号 / 管理员账号）、密码输入（可切换显示）；
- Element Plus 表单校验：账号、密码必填，超长/非法输入由后端二次校验；
- 请求期间按钮 loading，避免重复提交；
- 登录失败（密码错误、账号不存在、账号停用、账号已停用、服务异常等）以消息条提示；
- “记住账号”只保存账号到 `localStorage`，**不保存密码**；
- 左上角服务状态徽标定时检测 `/api/health`，点击可手动重试；
- 状态展示包括：服务运行正常、数据库连接异常（后端在线但数据库不可用）、服务暂未连接（后端不可达）；
- 演示账号快捷卡片仅用于课程演示，上线前应移除。

### 6.2 认证链路

```text
Vue 登录表单
  │ POST /api/auth/login { username, password }
  ▼
AuthController → AuthService → AuthenticationManager
  │ DaoAuthenticationProvider
  │   ├─ CustomUserDetailsService 查询 sys_user
  │   └─ BCryptPasswordEncoder 校验密码
  ▼
更新 last_login_time → JwtTokenProvider 签发 JWT（默认 8 小时）
  │
  ▼
前端 Pinia 保存 user，localStorage 保存 token + user
  │ 页面刷新后通过 GET /api/auth/me 重新确认令牌
  ▼
Axios 请求拦截器：Authorization: Bearer <token>
  │
  ▼
JwtAuthenticationFilter：验证签名与有效期 → 回查数据库 → 写入 SecurityContext
  │
  ├─ 未认证：RestAuthenticationEntryPoint 返回 401 JSON
  ├─ 已登录但角色权限不足：Controller 方法级 @PreAuthorize 拒绝，全局异常处理器返回 403 JSON
  └─ 令牌有效且权限满足：接口返回数据
```

补充说明：

- 后端为无状态认证，不创建 HttpSession；`POST /api/auth/logout` 只是语义接口，前端负责清除本地令牌，服务端不会保存已签发令牌。
- 退出登录后，如果 JWT 尚未过期，直接拿旧令牌请求仍可能通过；这是纯无状态 JWT 的已知限制。若后续需要“立即失效”，可以增加令牌黑名单、令牌版本号或改用短期令牌 + 刷新令牌方案。
- 每个需要登录的请求都会回查数据库中的 `status`，因此账号被停用或删除后，旧令牌会立即失效。
- 修改密码目前不会使已签发令牌立即失效（同样受无状态方案限制）。
- 统一错误提示：账号不存在与密码错误都返回“账号或密码错误”，避免账号枚举；停用账号返回“账号已被停用，请联系管理员”。
- 密码字段使用 `@JsonIgnore`，不会出现在任何 JSON 响应中。
- 角色已写入 Spring Security 权限（`ROLE_ADMIN` / `ROLE_STUDENT` / `ROLE_WORKER`），接口同时使用方法级 `@PreAuthorize` 与业务层角色/归属校验。

### 6.3 前端路由与会话保护

- `/dashboard`、`/repairs` 需要登录；`/admin` 额外要求 `ADMIN` 角色，非管理员会被路由守卫送回工作台。
- 页面刷新后，路由守卫会调用 `GET /api/auth/me` 校验令牌；无效则清理并回到登录页。
- 登录成功后支持通过 `redirect` 参数回跳原页面；`resolveSafeRedirect` 只允许站内路径，避免开放重定向。
- 接口返回 401 时（登录接口除外），Axios 响应拦截器会清理本地登录态并跳转 `/login?expired=1`；登录页显示过期提示后会清理 `expired` 参数并保留 `redirect`。
- 已登录用户访问 `/login` 会自动回到工作台；未知路径显示 404 页面。

### 6.4 响应式布局与侧边栏

侧边栏会根据可用宽度自动调整，而不是在中等宽度直接消失：

| 窗口宽度 | 侧边栏形态 | 说明 |
| --- | --- | --- |
| 大于 1180px | 完整侧边栏（252px） | 显示品牌文字、菜单名称和底部状态卡片 |
| 641px - 1180px | 图标栏（78px） | 始终固定可见，只显示 Logo 和菜单图标；鼠标悬停图标可看到名称提示（原生 title），主内容区自动留出 78px 左边距 |
| 640px 及以下 | 抽屉导航 | 侧边栏默认隐藏，点击左上角菜单按钮打开，带遮罩 |

补充说明：

- 浏览器缩放和系统缩放会改变 CSS 视口宽度。例如一个在 100% 缩放下宽度为 1366px 的窗口，在 150% 缩放后 CSS 宽度约为 911px，会进入“图标栏”模式，这是预期行为；即使窗口变窄，左侧导航也不会消失。
- 工作台在 ≤860px 时会隐藏右侧装饰插画并改为单列卡片，避免窄窗口/高缩放下内容溢出。
- 如果你希望中等宽度仍然显示完整菜单文字，可以把 `frontend/src/layouts/MainLayout.vue` 中侧栏模式区间的 `max-width: 1180px` 调小，或把浏览器窗口拉宽/降低缩放比例。

![紧凑侧边栏（1024px 宽度）](docs/screenshots/dashboard-compact.png)

---

## 7. 报修业务规则

### 7.1 工单状态流转

```text
          学生提交                  管理员分配/改派
 (空) ──────────────► SUBMITTED ─────────────────► ASSIGNED
                         │                          │
                         │ 学生取消                  │ 维修员记录“处理中”
                         ▼                          ▼
                     CANCELLED                 PROCESSING
                         ▲                          │
                         │ 管理员取消                │ 维修员记录“已完成”（必须填写维修说明）
                         └──────────────────── COMPLETED ──► 学生评价（1-5 星，一次）
```

状态说明：

| 状态 | 含义 | 可执行操作 |
| --- | --- | --- |
| `SUBMITTED` | 学生已提交，等待受理 | 管理员分配、管理员取消；学生可取消自己的工单 |
| `ASSIGNED` | 已分配维修员，尚未开始处理 | 管理员改派、管理员取消；维修员可记录“处理中”或“已完成” |
| `PROCESSING` | 维修员已开始处理 | 管理员取消；维修员可继续记录处理进展或“已完成”；不能改派 |
| `COMPLETED` | 维修已完成 | 学生评价（每单一次）；其他角色只读，可查看评价 |
| `CANCELLED` | 已取消，不再流转 | 仅可查看；维修员、管理员均不能再处理/改派/取消 |

### 7.2 权限与校验要点

- **学生**只能看到自己的工单；只能取消自己 `SUBMITTED` 状态的工单；只能评价自己 `COMPLETED` 的工单；评价只能提交一次。
- **维修员**只能看到/处理分配给自己的工单；仅能处理 `ASSIGNED`、`PROCESSING` 的工单；选择 `COMPLETED` 时必须填写维修说明。
- **管理员**可查看全部工单；只能分配 `SUBMITTED` 的工单、改派 `ASSIGNED` 的工单；不能改派 `PROCESSING`、不能重新分配/取消 `COMPLETED` 或 `CANCELLED` 工单；不能停用当前登录账号。
- 接口权限不足统一返回 403，而不是 500；未登录返回 401。
- 报修分类必须存在且处于启用状态；分类改名时同步更新历史工单的分类名称；被工单使用的分类不能删除，只能停用。
- 维修说明最长 1000 字、分配备注最长 500 字、评价内容最长 500 字；提交报修标题最长 100 字、描述最长 1000 字。
- “智能分类与描述优化”是后端本地关键字规则（网络/水电/门窗/家具/其他）和描述整理，不是外部 AI 服务；如果建议的分类已被管理员停用或改名，前端不会应用该建议，需由学生重新选择有效分类。

### 7.3 数据范围说明

- 学生提交工单时可以选择任意已启用的宿舍楼/房间（后端只校验楼栋与房间的从属关系），未限制为本人房间。这样既支持代报修，也支持公共区域报修；如果要求严格限制，请按第 1.3 节说明调整业务规则。
- 学生可自行注册，宿舍楼/房间信息选填；管理员也可为学生创建账号。报修位置以提交时选择的房间为准。
- 当前列表接口返回全部数据，前端做筛选和分页；在课程演示规模下运行正常，数据量大时建议改为服务端分页。

---

## 8. 数据库设计

### 8.1 当前实例

| 项目 | 值 |
| --- | --- |
| 实例 | 项目独立 MySQL 8（不占用/不修改系统 3306 服务） |
| 地址 | `127.0.0.1:3307` |
| 数据目录 | `.local/mysql/data`（Git 忽略） |
| 数据库 | `dorm_repair`，字符集 `utf8mb4`，排序规则 `utf8mb4_unicode_ci` |
| 应用账号 | `dorm_app` / `DormRepair@3307`（本地开发默认值） |
| root 密码 | 本地实例 root 密码，保存于 `.local/mysql/root-password.txt`；不提交到 Git |
| 配置文件 | `.local/mysql/my.ini` |
| 运行日志 | `.local/mysql/logs/mysqld.err` |

> 项目本地实例只监听 `127.0.0.1`，并关闭了 X Plugin（`mysqlx=0`）和二进制日志，避免与系统 MySQL 的 33060 等端口冲突。以上账号密码均为**本地开发用途**，不要用于生产环境。

### 8.2 数据表

| 表 | 用途 | 关键字段 |
| --- | --- | --- |
| `sys_user` | 学生、维修员、管理员共用账号 | `username` 唯一、`password`（BCrypt 密文）、`role`、`status`、`building_name`、`room_no` |
| `dorm_building` | 宿舍楼 | `name` 唯一、`description`、`status` |
| `dorm_room` | 宿舍房间 | `building_id`、`room_no`、`floor`、`status`，`(building_id, room_no)` 唯一 |
| `repair_category` | 报修分类 | `name` 唯一、`description`、`status` |
| `repair_order` | 报修工单 | `order_no` 唯一、`student_id`、`building_id`、`room_id`、`title`、`description`、`category`、`urgency`、`status` |
| `repair_attachment` | 工单图片附件 | `order_id`、随机 `storage_key`、服务端识别格式、压缩后大小与尺寸 |
| `repair_assignment` | 工单分配/改派记录 | `order_id` 唯一（一张工单一名当前维修员）、`worker_id`、`assigned_by`、`remark`、`assigned_time` |
| `repair_handling` | 维修处理记录 | `order_id`、`worker_id`、`handle_status`（PROCESSING/COMPLETED）、`handle_result`、`complete_time` |
| `repair_evaluation` | 完工评价 | `order_id` 唯一、`student_id`、`rating`（1-5）、`comment` |
| `repair_notification` | 站内通知 | `user_id`、工单、通知类型/内容、未读状态及 SLA 去重键 |
| `audit_event` | 操作审计事件 | 操作者快照、动作、对象、JSON 变更前后值、来源地址和时间 |

`sys_user` 字段：

| 字段 | 类型 | 约束 / 说明 |
| --- | --- | --- |
| `id` | `BIGINT` | 主键，自增 |
| `username` | `VARCHAR(50)` | 登录账号（管理员账号 / 学号 / 维修员工号），唯一 |
| `password` | `VARCHAR(100)` | BCrypt 密文，禁止明文存储；接口不返回 |
| `real_name` | `VARCHAR(50)` | 真实姓名 |
| `role` | `VARCHAR(20)` | `ADMIN` / `STUDENT` / `WORKER` |
| `phone` | `VARCHAR(20)` | 手机号 |
| `email` | `VARCHAR(100)` | 邮箱 |
| `gender` | `TINYINT` | 0 未知，1 男，2 女 |
| `building_name` | `VARCHAR(50)` | 学生所在宿舍楼（展示用） |
| `room_no` | `VARCHAR(20)` | 学生所在房间号（展示用） |
| `status` | `TINYINT` | 1 启用，0 停用 |
| `last_login_time` | `DATETIME` | 最近登录时间，登录成功时更新 |
| `create_time` / `update_time` | `DATETIME` | 创建/更新时间 |

数据完整性相关约束：

- `sys_user`：用户名唯一索引、角色/状态/性别 CHECK 约束；
- `dorm_room`：楼栋外键、`(building_id, room_no)` 唯一；
- `repair_order`：学生/楼栋/房间外键，工单号唯一；
- `repair_assignment`：工单外键、工单唯一（确保一张工单只有一条当前分配记录）、维修员/分配管理员外键；
- `repair_handling`：工单/维修员外键；
- `repair_evaluation`：工单唯一（确保每单只能评价一次）、评分 1-5 CHECK 约束、学生外键；
- `repair_attachment`、`repair_notification`：附件和通知均关联工单/用户，通知去重键唯一；
- `audit_event`：记录操作者快照；删除用户后保留历史记录（操作者外键置空）。

> `repair_assignment` 只保留当前分配，改派会覆盖原分配信息；`repair_handling` 保留历次处理记录。因此改派后旧维修员不再有该工单的查看权限，但历史处理记录仍保留在数据库中。

### 8.3 SQL 脚本

| 文件 | 用途 |
| --- | --- |
| `sql/dorm_repair.sql` | 创建数据库、11 张表、演示账号、楼栋/房间、报修分类、5 条覆盖各状态的演示工单及处理/评价数据；使用 `CREATE TABLE IF NOT EXISTS`、`INSERT IGNORE` 等，可重复执行 |
| `sql/create_app_user.sql` | 创建 `dorm_app` 账号并授予 `dorm_repair.*` 的业务权限；会重置为默认本地密码，仅建议在本地初始化时执行 |
| `scripts/setup-local-mysql.ps1` | 初始化独立 MySQL 实例并自动执行以上 SQL，同时保存本地 root 密码 |

演示账号密码均以 BCrypt 密文写入 SQL（管理员 `admin123`、其余演示账号 `123456`）。修改默认密码后，如需重新生成密文，可借助 Spring Security 的 `BCryptPasswordEncoder`。

### 8.4 重置数据库

仅开发环境需要时：

1. 停止后端；
2. 在 MySQL 中删除 `dorm_repair` 数据库，再重新执行 `sql/dorm_repair.sql`（如需重建应用账号，再执行 `sql/create_app_user.sql`）；
3. 重新启动后端。

如果要彻底重建项目独立 MySQL 实例：先执行 `scripts/stop-local-mysql.ps1`，确认实例已停止后，再删除 `.local\mysql` 目录并重新执行 `setup-local-mysql.ps1`。**这会丢失所有本地数据，请先确认不需要保留。**

---

## 9. 接口说明

### 9.1 约定

- 基础地址：`http://127.0.0.1:8080/api`（前端开发环境通过 Vite 代理以同源 `/api` 访问）；
- 请求与响应均为 JSON（UTF-8）；
- 统一响应结构：

  ```json
  { "code": 200, "message": "提示信息", "data": {} }
  ```

- HTTP 状态码与业务 `code` 保持一致：成功 200，参数错误 400，未登录/认证失败 401，无权限 403，不存在 404，数据冲突 409，服务异常 500/503。
- 需要登录的接口在请求头携带：`Authorization: Bearer <token>`。
- 可直接导入 `docs/api-examples.http` 到 VS Code REST Client 或 JetBrains HTTP Client 调试全部接口；下面只列关键示例。

### 9.2 认证与健康检查

| 方法 | 路径 | 是否需要登录 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/health` | 否 | 健康检查；数据库不可用时返回 503，`data` 中保留 `service` 标识 |
| POST | `/api/auth/login` | 否 | 账号密码登录，返回 JWT（`expiresIn` 默认 28800 秒）与用户信息 |
| POST | `/api/auth/register` | 否 | 学生自助注册；服务端固定创建 `STUDENT` 角色，密码 BCrypt 加密 |
| POST | `/api/auth/password-recovery` | 否 | 提交找回密码申请；公开接口只做账号、姓名、注册手机号匹配，并向管理员发送人工核验通知，不直接重置密码 |
| GET | `/api/auth/me` | 是 | 当前登录用户信息，用于刷新页面后恢复会话 |
| POST | `/api/auth/logout` | 是 | 退出登录语义接口；JWT 无状态，前端清空本地令牌 |

### 9.3 报修接口（`/api/repairs`）

| 方法 | 路径 | 允许角色 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/repairs/categories` | 所有已登录角色 | 启用中的报修分类（下拉框数据源） |
| GET | `/api/repairs/buildings` | STUDENT、ADMIN | 启用中的宿舍楼 |
| GET | `/api/repairs/rooms?buildingId=` | STUDENT、ADMIN | 指定楼栋下启用的房间 |
| GET | `/api/repairs/workers` | ADMIN | 启用中的维修员列表 |
| POST | `/api/repairs` | STUDENT | 提交报修：`buildingId`、`roomId`、`title`、`description`、`category`、`urgency` |
| GET | `/api/repairs` | 所有已登录角色 | 按角色返回：学生看自己的、维修员看分配给自己的（含历史）、管理员看全部 |
| GET | `/api/repairs/stats` | 所有已登录角色 | 当前角色可见范围内的状态统计（含 `cancelled`） |
| POST | `/api/repairs/suggest` | STUDENT | 本地规则分类与描述整理 |
| GET | `/api/repairs/{id}` | 工单所属学生、当前分配维修员、ADMIN | 工单详情（含学生/维修员/宿舍信息） |
| GET | `/api/repairs/{id}/handling` | 同上 | 处理记录列表（按时间倒序） |
| GET | `/api/repairs/{id}/evaluation` | 同上 | 评价内容；未评价时 `data` 为 null |
| POST | `/api/repairs/{id}/evaluation` | STUDENT（本人） | 评价已完成工单：`rating`（1-5）、`comment`（≤500 字） |
| POST | `/api/repairs/{id}/attachments` | 工单所属学生（仅 SUBMITTED） | multipart 字段 `file`；仅真实 JPEG/PNG，≤5 MB，每单最多 5 张 |
| GET | `/api/repairs/{id}/attachments` | 工单可见用户 | 获取附件元数据列表 |
| POST | `/api/repairs/{id}/assign` | ADMIN | 分配 (`SUBMITTED`) 或改派 (`ASSIGNED`)：`workerId`、`remark` |
| POST | `/api/repairs/{id}/handle` | WORKER（当前分配人） | 记录处理：`handleStatus` = `PROCESSING`/`COMPLETED`、`handleResult`；`COMPLETED` 时说明必填 |
| POST | `/api/repairs/{id}/cancel` | 学生本人（仅 `SUBMITTED`）或 ADMIN（未完工/未取消） | 取消工单 |
| GET | `/api/attachments/{id}/content` | 工单可见用户 | 私有图片内容；必须使用认证请求，不能通过公开静态 URL 访问 |

示例：提交报修

```http
POST /api/repairs
Authorization: Bearer <student-token>
Content-Type: application/json

{
  "buildingId": 1,
  "roomId": 1,
  "title": "宿舍灯具不亮",
  "description": "寝室主灯打开后没有反应，开关指示正常。",
  "category": "水电",
  "urgency": "NORMAL"
}
```

示例：评价已完成工单（工单 4 属于学生 `20241001`，尚未评价；种子评价在工单 5）

```http
POST /api/repairs/4/evaluation
Authorization: Bearer <student-token>
Content-Type: application/json

{
  "rating": 5,
  "comment": "维修及时，处理结果很好。"
}
```

示例：记录处理

```http
POST /api/repairs/2/handle
Authorization: Bearer <worker-token>
Content-Type: application/json

{
  "handleStatus": "COMPLETED",
  "handleResult": "已更换水龙头阀芯并测试无渗漏。"
}
```

常见错误示例：

```json
{ "code": 401, "message": "账号或密码错误", "data": null }
```

```json
{ "code": 403, "message": "没有权限执行该操作", "data": null }
```

```json
{ "code": 400, "message": "请填写维修说明", "data": null }
```

```json
{ "code": 409, "message": "账号已存在", "data": null }
```

```json
{ "code": 409, "message": "分类名称已存在", "data": null }
```

### 9.4 站内通知接口（`/api/notifications`，需要登录）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/notifications?unreadOnly=false&limit=50` | 当前用户的通知列表（最多 100 条） |
| GET | `/api/notifications/unread-count` | 当前用户未读通知数量 |
| PATCH | `/api/notifications/{id}/read` | 将本人通知标记为已读 |

派单、维修进度/完成、取消等事件会触发通知。后台每分钟检查 SLA：未派单超过 2 小时、已派单但未开始超过 4 小时、处理中超过 24 小时；同一工单/接收者/超时阶段只提醒一次。

### 9.5 管理员接口（`/api/admin`，全部要求 ADMIN）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/users` | 用户列表（不返回密码字段） |
| POST | `/api/admin/users` | 新增用户：`username`、`password`（6-50 位）、`realName`、`role`、`phone`、`email`、`gender`、`buildingName`、`roomNo`、`status` |
| PATCH | `/api/admin/users/{id}/status` | 启用/停用账号：`{ "status": 0/1 }`；不能停用当前登录账号 |
| PUT | `/api/admin/users/{id}` | 编辑姓名、角色、联系方式、性别及宿舍楼/房间资料 |
| PATCH | `/api/admin/users/{id}/password` | 管理员重置密码：`{ "password": "至少 8 位新密码" }` |
| GET/POST | `/api/admin/buildings` | 查询楼栋 / 新增楼栋 |
| PUT/PATCH | `/api/admin/buildings/{id}`、`/api/admin/buildings/{id}/status` | 编辑楼栋资料 / 启用停用 |
| GET/POST | `/api/admin/rooms` | 查询房间 / 新增房间；可使用 `buildingId` 筛选 |
| PUT/PATCH | `/api/admin/rooms/{id}`、`/api/admin/rooms/{id}/status` | 编辑房间 / 启用停用；已被工单引用的房间位置不可修改 |
| GET | `/api/admin/categories` | 全部分类（含停用） |
| POST | `/api/admin/categories` | 新增分类：`name`（≤30，唯一）、`description`（≤200）、`status` |
| PUT | `/api/admin/categories/{id}` | 编辑分类；改名会同步历史工单，分类可停用 |
| DELETE | `/api/admin/categories/{id}` | 删除未被任何工单使用的分类；被使用时返回 400，请改为停用 |
| GET | `/api/admin/stats` | 用户数、维修员数、工单总数及 `submitted/assigned/processing/completed/cancelled` 统计 |
| GET | `/api/admin/audit-events?limit=100` | 最近审计事件（最多 200 条） |

用户与角色约束：

- 角色只能是 `ADMIN`、`STUDENT`、`WORKER`；
- 新增用户密码长度 6-50 位；重复账号返回 409；
- 邮箱填写时需符合邮箱格式；手机号、姓名、楼栋、房间等字段有长度限制；
- 管理员创建/编辑学生时可选楼栋与房间；学生仍可为任意启用房间报修。

---

## 10. 配置项

### 10.1 后端（`backend/src/main/resources/application.yml`）

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | 后端 HTTP 端口 |
| `DB_URL` | `jdbc:mysql://127.0.0.1:3307/dorm_repair?...` | JDBC 连接串 |
| `DB_USERNAME` | `dorm_app` | 数据库账号 |
| `DB_PASSWORD` | `DormRepair@3307` | 数据库密码（本地开发默认值） |
| `JWT_SECRET` | 仓库内的 Base64 开发密钥 | JWT HMAC 密钥，Base64 编码且解码后至少 32 字节 |
| `JWT_EXPIRATION_MS` | `28800000` | 令牌有效期（毫秒），默认 8 小时 |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | 允许跨源访问的前端 Origin，逗号分隔 |
| `UPLOAD_DIRECTORY` | `../.local/uploads` | 报修图片私有存储目录；相对路径按后端进程工作目录解析，部署时应配置持久化磁盘路径 |

图片上传的单文件上限为 5 MB、单个请求上限为 6 MB；仅支持 JPEG/PNG，每张工单最多 5 张图片。服务端会解码校验并重新编码，最长边缩放至 1920 像素。上传目录不要放在 Web 静态资源目录中。

修改方式：在启动后端的终端设置环境变量，例如：

```powershell
$env:DB_PASSWORD = 'your-password'
$env:JWT_SECRET = '<Base64 编码、解码后至少 32 字节的新密钥>'
powershell -ExecutionPolicy Bypass -File .\scripts\start-backend.ps1
```

或者直接编辑 `application.yml`（修改前请确认不要提交真实生产密钥）。生产环境务必通过环境变量覆盖 JWT 密钥与数据库密码。

### 10.2 前端

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `VITE_API_BASE_URL` | `/api` | 浏览器请求后端的基础地址；前后端不同源时设为完整地址，如 `http://127.0.0.1:8080/api` |
| `VITE_API_PROXY_TARGET` | `http://127.0.0.1:8080` | Vite 开发代理转发目标 |

使用方式：复制 `frontend/.env.example` 为 `.env.local` 后修改，重启 `npm run dev` 生效。

Vite 开发服务器把 `/api` 代理到后端，所以开发时浏览器看到的是同源请求，不涉及 CORS；同时后端仍配置了 CORS 白名单，便于前后端分离部署或直接调试后端接口。

### 10.3 生产部署提示

当前版本以本地开发为主，前端使用 Vite 开发服务器。部署到服务器时，可以：

- 执行 `npm run build` 生成 `frontend/dist`，由 Nginx 等静态服务器托管；
- 将 `/api` 反向代理到 Spring Boot 后端；
- 配置 `CORS_ALLOWED_ORIGINS`（如果前后端不同源）；
- 使用 HTTPS，更改默认数据库密码与 `JWT_SECRET`，移除演示账号与登录页演示账号卡片。

---

## 11. 项目结构

```text
Dorm-Repair-Request/
├── backend/                              # Spring Boot 后端
│   ├── pom.xml                           # 依赖、Surefire Mockito self-attach 配置
│   └── src/
│       ├── main/java/com/dormrepair/
│       │   ├── DormRepairApplication.java
│       │   ├── common/                   # ApiResponse、BusinessException
│       │   ├── config/SecurityConfig.java # 无状态 JWT、CORS、PasswordEncoder
│       │   ├── controller/               # AuthController、HealthController、RepairController、AdminController
│       │   ├── dto/                      # 登录、用户、报修提交/分配/处理/评价/统计/建议等 DTO
│       │   ├── entity/                   # User、DormBuilding、DormRoom、RepairCategory、RepairOrder
│       │   ├── exception/                # GlobalExceptionHandler（含 403/409 映射）
│       │   ├── mapper/                   # UserMapper、RepairMapper
│       │   ├── security/                 # JWT 过滤器/提供器、UserDetails、401/403 处理器
│       │   └── service/                  # AuthService、RepairService（工单与分类业务规则）
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── mapper/                   # UserMapper.xml、RepairMapper.xml
│       └── test/java/...                 # JWT、异常映射、认证、报修与图片附件规则单元测试（29 个）
├── frontend/                             # Vue 3 前端
│   ├── package.json / package-lock.json
│   ├── vite.config.js                    # 别名、开发代理、构建配置
│   ├── index.html
│   ├── .env.example
│   └── src/
│       ├── main.js / App.vue
│       ├── api/                          # Axios 实例、认证、报修、管理员、健康检查接口
│       ├── components/BrandMark.vue      # 品牌 Logo
│       ├── layouts/MainLayout.vue        # 侧边栏 + 动态标题顶栏 + 内容区
│       ├── router/index.js               # 路由表、登录守卫与管理员路由限制
│       ├── stores/auth.js                # Pinia 登录态
│       ├── styles/main.css               # 主题变量与基础样式
│       ├── utils/                        # 本地存储、时间格式化、安全回跳
│       └── views/                        # LoginView、DashboardView、RepairsView、AdminView、NotFoundView
├── sql/
│   ├── dorm_repair.sql                   # 11 张业务表、种子账号/工单/处理/评价数据
│   └── create_app_user.sql               # 应用数据库账号
├── scripts/
│   ├── setup-local-mysql.ps1             # 初始化/升级项目独立 MySQL
│   ├── start-local-mysql.ps1             # 启动项目独立 MySQL
│   ├── stop-local-mysql.ps1              # 关闭项目独立 MySQL
│   ├── start-backend.ps1                 # 启动后端（当前终端）
│   ├── start-frontend.ps1                # 启动前端（当前终端）
│   └── start-all.ps1                     # 一键启动三个服务
├── docs/
│   ├── api-examples.http                 # 全量接口调试示例
│   └── screenshots/                      # 最新界面截图
├── .local/                               # 本地运行数据（Git 忽略）
│   ├── mysql/                            # 独立实例数据、配置、日志、root 密码文件
│   ├── backups/                          # 本地数据库备份（例如修复前主库备份）
│   ├── logs/                             # 启动与验证日志
│   └── screenshots/                      # 联调过程截图
├── .gitignore
└── README.md
```

---

## 12. 验证记录

### 12.1 本次修复后的验证

以下验证均在当前工作区实际执行：

| 验证项 | 结果 |
| --- | --- |
| 后端 `mvn test` | 通过：29 个单元测试，0 失败（JWT 4、异常映射 2、认证服务 3、报修业务规则 16、附件规则 4） |
| 后端 `mvn package` | 通过，生成可执行 JAR |
| 前端 `npm run build` | 通过，构建产物生成于 `frontend/dist` |
| 隔离数据库 API 回归 | 68 项断言全部通过：权限 403、用户/密码脱敏、维修员历史工单、分类联动/改名/停用/删除限制、派单/改派/处理/评价/取消、参数校验、统计 |
| 浏览器 UI 回归（无头 Edge） | 通过：动态分类下拉、学生界面取消工单、管理员按钮状态（提交=分配+取消、已分配=改派+取消、处理中仅取消、已完成仅详情）、管理员控制台含“已取消”、维修员历史完工工单与评价展示、移动端页面 |
| 健康检查与数据库连接 | 通过：`/api/health` 返回 200，后端和数据库均为 UP |
| 控制台与运行时异常 | 浏览器回归未发现 error 或未捕获异常 |
| 项目本地数据库 | 已执行幂等升级脚本补齐附件、通知和审计表；原有用户/工单数据保留，新增接口可正常读取数据库数据 |
| 文档截图 | 使用主库干净种子数据重新生成：登录/笔记本/移动端、工作台、学生/管理员工单页、管理员控制台、维修员评价详情 |

### 12.2 主数据库修复记录

修复前的主数据库存在两个环境遗留问题：

1. `dorm_building` 中两条楼栋名称是乱码（“1鍙锋ゼ”“2鍙锋ゼ”），导致前端/接口位置显示异常；
2. `repair_order` 的 1 号记录是一条旧测试工单（标题和分类为“????”），覆盖了种子工单 `RO-DEMO-0001` 的 ID。

处理方式：在停止后端后使用 `mysqldump` 完整备份了旧主库，再按 `sql/dorm_repair.sql` 重新初始化主库。备份文件位于：

```text
.local/backups/dorm_repair_before_fix_20261228-095053.sql
```

当前主库数据为干净的演示种子状态，修复后登录、工单、分类、评价接口均验证通过。

### 12.3 演示种子工单

| 工单号 | 学生 | 位置 | 分类 | 状态 | 处理/评价 |
| --- | --- | --- | --- | --- | --- |
| `RO-DEMO-0001` | 林晓雨 | 1号楼 203 | 水电 | SUBMITTED | — |
| `RO-DEMO-0002` | 林晓雨 | 1号楼 203 | 水电 | ASSIGNED | 分配给周师傅 |
| `RO-DEMO-0003` | 陈浩 | 2号楼 508 | 网络 | PROCESSING | 李师傅处理中 |
| `RO-DEMO-0004` | 林晓雨 | 1号楼 204 | 家具 | COMPLETED | 周师傅完工 |
| `RO-DEMO-0005` | 陈浩 | 2号楼 509 | 门窗 | COMPLETED | 李师傅完工，学生评分 5 |

---

## 13. 常见问题

**Q1：访问 <http://127.0.0.1:5173> 提示无法连接？**
前端未启动。执行 `scripts\start-frontend.ps1`，或进入 `frontend` 执行 `npm run dev`。

**Q2：登录页一直显示“服务暂未连接”，或登录提示“无法连接到服务器”？**
确认后端已启动，访问 <http://127.0.0.1:8080/api/health> 看返回；确认本地 MySQL 在 3307 端口运行（`scripts\start-local-mysql.ps1`）。如果数据库启动失败，查看 `.local\mysql\logs\mysqld.err`。

**Q3：后端启动时报数据库连接失败，或报 `repair_category`/`repair_evaluation` 不存在？**
说明数据库还是旧结构或连接了错误实例。启动项目独立 MySQL 后执行 `scripts\setup-local-mysql.ps1`，它会补建缺失表并写入种子数据，不会清空已有数据；使用已有 MySQL 时重新执行 `sql\dorm_repair.sql`。同时检查 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` 或默认的 `application.yml` 是否匹配。

**Q4：提示 `Access denied for user 'dorm_app'@'localhost'`？**
项目独立实例可重新执行 `scripts\setup-local-mysql.ps1`，它会在不清空表数据的情况下将本地 `dorm_app` 密码恢复为默认值 `DormRepair@3307` 并幂等重放 SQL。若使用已有 MySQL，请使用实际的账号密码，或执行修改后的 `sql\create_app_user.sql`。

**Q5：为什么修改了学生报修分类，页面上还是旧选项？**
分类下拉框从 `/api/repairs/categories` 实时加载启用中的分类。请在管理员控制台确认该分类是否“启用”，然后重新进入“工单管理”页面；被停用的分类不会再出现在学生报修和筛选下拉框中。

**Q6：管理员工单页的按钮为什么和以前不一样了？**
按钮按状态显示：`SUBMITTED` 显示“分配/取消”，`ASSIGNED` 显示“改派/取消”，`PROCESSING` 仅显示“取消”，`COMPLETED/CANCELLED` 仅显示“详情”。这可以避免对已完成工单发起无效分配或改派。

**Q7：维修员能看到已完成的工单吗？**
可以。维修员列表现在包含分配给自己的全部状态工单；已完成工单的“处理”按钮为禁用状态，仍可打开详情查看处理记录和评价。

**Q8：8080 或 5173 端口被占用？**
关闭占用端口的进程后重启。后端可用环境变量 `SERVER_PORT` 改端口；前端端口在 `frontend/vite.config.js` 中修改为新的 `port`，并保持 `strictPort`。如果改端口后前端与后端不同源，请在 `CORS_ALLOWED_ORIGINS` 中加入新的前端 Origin。

**Q9：PowerShell 提示“禁止运行脚本”？**
在命令前加上 `-ExecutionPolicy Bypass`；本文所有脚本命令都已带上该参数。

**Q10：执行脚本时出现 `spawn EPERM` 或 esbuild 权限错误？**
这是受限运行环境对子进程/临时目录的限制，不是项目代码问题。在普通的 Windows PowerShell 或终端中运行脚本；如果使用 IDE 内置终端仍然受限，可换用 Windows Terminal。确认 `node -v`、`npm -v` 可用。

**Q11：为什么项目要单独开一个 3307 的 MySQL？**
为了避免影响你本机已有的 MySQL 服务（3306 及其数据），并且不需要知道系统 MySQL 的 root 密码。项目独立实例数据在 `.local\mysql\data`，使用自己的 root 密码文件和应用账号。如果不想使用独立实例，可以按第 4.5 节切换到已有 MySQL。

**Q12：刷新页面需要重新登录吗？**
不需要，只要 8 小时有效期内的 JWT 仍有效。刷新后路由守卫会调用 `/api/auth/me` 确认令牌并恢复用户信息；令牌过期或账号被停用则回到登录页。

**Q13：为什么退出后抓包还能用旧 token 调接口？**
当前采用无状态 JWT，服务端不保存 token 黑名单。前端退出已经清理本地令牌；如需“退出即失效”，后续可加入令牌撤销/版本机制。

**Q14：本地 MySQL 的 root 密码文件丢了？**
应用本身不需要 root 密码，日常使用 `dorm_app`。如果确实需要管理员操作但密码丢失，可在停止后端后使用全新数据目录重建本地实例（会丢失本地数据）：先运行 `stop-local-mysql.ps1`，确认实例停止，再删除 `.local\mysql` 并重新运行 `setup-local-mysql.ps1`。不要在未确认目标的情况下删除目录。

**Q15：学生可以给别的宿舍房间报修吗？**
可以。后端只校验楼栋与房间的从属关系，不限制为本人房间；如果课程要求“只能给本人宿舍报修”，需要调整业务规则和用户资料维护方式（见第 1.3 节）。

**Q16：工作台看不到左侧导航栏，或右侧内容看起来太宽？**
新版布局在 641-1180px 宽度区间会把侧边栏收成 78px 图标栏并保持可见，只有 ≤640px（手机等小屏）才使用抽屉导航；请先强制刷新页面（Ctrl+F5）加载新的前端资源。如果仍然看不到侧边栏，请确认浏览器窗口或缩放后的 CSS 宽度是否小于 641px，或把浏览器缩放调回 100%。

---

## 14. 安全说明

当前版本已经包含以下基础安全措施：

- 密码使用 BCrypt（cost 10）存储，数据库不保存明文；`User.password` 使用 `@JsonIgnore`，接口永不返回密码字段；
- JWT 使用 HMAC 签名，密钥长度不小于 256 位，令牌包含签发/过期时间，默认 8 小时有效；
- 登录失败统一提示账号或密码错误，避免账号枚举；停用账号单独提示；
- Spring Security 采用无状态会话，关闭表单登录、HTTP Basic、CSRF（令牌在 Authorization 请求头，不使用 Cookie 会话）；
- 未登录请求返回 JSON 401；已登录但角色权限不足返回 JSON 403（全局异常处理器专门处理 `AccessDeniedException`）；
- 接口使用 Bean Validation 和业务层校验（工单状态、角色、归属、分类/人员有效性、字段长度、唯一性），统一异常响应不返回堆栈；
- 角色权限同时由路由守卫、`@PreAuthorize` 和业务层校验把关；
- 默认 CORS 白名单仅包含本地 5173 端口；
- 管理员不能停用当前登录账号，避免误操作导致唯一管理员被锁定。

**投入正式使用前需要调整：**

1. 修改数据库密码和 `JWT_SECRET`，不要使用仓库/脚本中的本地开发默认值；
2. 删除或禁用演示账号，移除登录页“演示账号”快捷填入模块；
3. 启用 HTTPS；
4. 按部署域名收紧 `CORS_ALLOWED_ORIGINS`；
5. 增加登录失败限流、密码找回、管理员重置密码、操作审计与令牌撤销机制；
6. 对后续上传的报修图片做类型、大小与存储隔离校验；
7. 将数据库账号权限进一步按环境收紧，不要在生产环境使用 root 连接后端。

---

## 15. 后续规划

| 阶段 | 计划内容 |
| --- | --- |
| 下一阶段 | 报修图片上传/查看、楼栋与房间后台管理、学生只能为本人宿舍报修的权限规则（如需要）、用户资料编辑与管理员重置密码 |
| 体验增强 | 服务端分页/搜索、消息通知与超时提醒、管理员查看评价汇总与平均分、工单状态变更审计 |
| 工程增强 | 更多接口级自动化测试、Swagger/OpenAPI 文档、Docker 化部署、日志与审计、按需引入 Element Plus、令牌撤销/刷新机制 |

当前数据库脚本、种子数据和接口已覆盖报修核心闭环；后续功能建议沿用现有的 MyBatis XML + Service 业务规则 + Vue 组合式 API 结构增量实现，并在每个阶段同步更新 README、接口示例、截图与回归测试。
