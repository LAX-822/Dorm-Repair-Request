# DormCare · 学生宿舍报修系统

> **第一阶段交付**：搭建项目、创建数据库、完成登录和前后端连接。

DormCare 是一个面向高校学生宿舍的报修系统。学生可以提交宿舍故障报修，维修员可以处理工单，管理员可以统一调度。当前仓库完成的是第一阶段：前后端分离工程、MySQL 数据库、基于 Spring Security + JWT 的登录认证，以及 Vue 3 登录页、路由守卫和登录后的工作台。

![DormCare 登录页](docs/screenshots/login.png)

![DormCare 工作台](docs/screenshots/dashboard.png)

---

## 1. 第一阶段交付范围

| 模块 | 完成内容 |
| --- | --- |
| 项目搭建 | `backend`（Spring Boot + Spring MVC）、`frontend`（Vue 3 + Vite）前后端分离结构，统一的依赖与启动脚本 |
| 数据库 | 创建 `dorm_repair` 数据库和 `sys_user` 表，初始化 5 个演示账号（管理员、学生、维修员） |
| 后端登录 | `POST /api/auth/login` 账号密码登录，BCrypt 密码校验，JWT 签发，登录失败统一提示 |
| 登录鉴权 | 无状态 JWT 过滤器、`GET /api/auth/me`、`POST /api/auth/logout`，401/403 JSON 响应，CORS 白名单 |
| 前端登录 | 登录页、演示账号快捷填入、表单校验、记住账号、服务状态检测、错误提示 |
| 会话管理 | Pinia + `localStorage` 保存登录态，Axios 自动携带 `Authorization`，401 自动清理登录态并回到登录页 |
| 路由守卫 | 未登录访问工作台跳转登录页；已登录访问登录页回到工作台；404 页面；登录后安全回跳 |
| 工作台 | 当前用户信息展示、后端服务与数据库连接实时检测、第一阶段完成状态、后续开发路线 |
| 工程化 | 一键启动/本地 MySQL 初始化/启停脚本、README、接口示例、自动化测试与浏览器联调验证 |

当前已实现：学生提交报修、按角色查看工单、管理员分配维修人员、维修人员记录处理（处理中/已完成）。图片上传、评价、用户管理、楼栋管理等仍为后续功能。

---

## 2. 技术栈

| 层次 | 技术选型 |
| --- | --- |
| 后端框架 | Spring Boot 3.4.6（Spring MVC）、Spring Security 6.4.6、Bean Validation |
| 持久层 | 原生 MyBatis（`mybatis-spring-boot-starter` 3.0.4，未使用 MyBatis-Plus）、XML Mapper |
| 数据库 | MySQL 8（本机验证版本 8.0.46），HikariCP 连接池 |
| 认证 | JWT（JJWT 0.12.6），密码使用 BCrypt 存储 |
| 构建 | Maven 3.9+，Java 17 语言级别（本机使用 JDK 25 运行验证） |
| 前端 | Vue 3.5、Vue Router 4.6、Pinia 2.3、Element Plus 2.14、Axios、Vite 6.4 |
| 运行环境 | Windows 11、Node.js 24、PowerShell 5.1+ |

前端实际安装版本由 `frontend/package-lock.json` 锁定。Element Plus 采用整包引入，以换取更简单的维护方式；后续可改为按需引入以减小打包体积。

---

## 3. 界面预览

| 登录页（1366×768 笔记本） | 工作台（移动端） |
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
- MySQL 8.0 已安装（仅项目独立实例需要本机存在 `mysqld.exe`，不会动你原有的 3306 MySQL 服务）。

当前工作区已经初始化好项目独立的 MySQL 实例：**端口 3307**、数据库 `dorm_repair` 已创建、5 个演示账号已写入。数据位于 `.local/mysql/data`（被 Git 忽略）。如果实例没有运行（例如电脑重启后），执行启动脚本即可，不需要重新建库。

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

如果 PowerShell 提示禁止运行脚本，请保留上面命令中的 `-ExecutionPolicy Bypass` 参数，或执行 `Set-ExecutionPolicy -Scope Process Bypass` 后重试。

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

> 前端开发服务器固定使用 `127.0.0.1:5173`，后端固定使用 `8080`；端口被占用时请先释放端口，或参考第 9 节修改配置。

### 4.4 全新环境：初始化本地 MySQL

如果删除了 `.local` 目录、重新克隆了仓库，或第一次在另一台电脑上运行：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\setup-local-mysql.ps1
```

该脚本会：

- 在 `.local\mysql\data` 初始化一个独立的 MySQL 数据目录（**不会修改 3306 的系统 MySQL 服务**）；
- 启动实例并在 `127.0.0.1:3307` 上监听；
- 执行 `sql/create_app_user.sql` 与 `sql/dorm_repair.sql`；
- 创建应用账号 `dorm_app`（只拥有 `dorm_repair` 库权限）；
- 设置本地 root 密码并把密码保存到 `.local\mysql\root-password.txt`；
- 验证应用账号能查询到种子用户。

脚本可重复执行，已存在的表和数据不会被覆盖。

> 要求本机已安装 MySQL 8。脚本会自动探测 `C:\Program Files\MySQL\MySQL Server *`；如果 MySQL 安装在其他位置，请使用 `-MySqlBaseDir 'D:\MySQL\MySQL Server 8.0'` 指定。首次初始化后，`start-local-mysql.ps1` 也可以自动探测。

### 4.5 改用已有 MySQL（可选）

如果你想使用本机 3306 端口上已有的 MySQL 服务，也可以不启用项目独立实例。

1. 登录已有 MySQL，执行建库脚本（路径按实际调整）：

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

### 4.6 构建与测试

```powershell
# 后端单元测试 + 打包
cd backend
mvn test
mvn package

# 前端生产构建
cd frontend
npm run build
```

后端单元测试目前覆盖 JWT 的签发、解析、篡改、过期和非法令牌场景（共 4 个用例）。

---

## 5. 演示账号

| 角色 | 账号 | 密码 | 姓名 | 宿舍 / 房间 |
| --- | --- | --- | --- | --- |
| 管理员（ADMIN） | `admin` | `admin123` | 张老师 | — |
| 学生（STUDENT） | `20241001` | `123456` | 林晓雨 | 1号楼 203 |
| 学生（STUDENT） | `20241002` | `123456` | 陈浩 | 2号楼 508 |
| 维修员（WORKER） | `W1001` | `123456` | 周师傅 | — |
| 维修员（WORKER） | `W1002` | `123456` | 李师傅 | — |

- 登录页的“演示账号”区域可以点击卡片一键填入：管理员、学生 `20241001`、维修员 `W1001`。
- 这些账号与密码仅用于课程演示，**部署到公网或正式环境前必须修改/删除**。
- 数据库字段 `status` 为 0 的账号会被拒绝登录，提示“账号已被停用，请联系管理员”。

---

## 6. 登录与认证说明

### 6.1 登录页

- 账号输入（学号 / 工号 / 管理员账号）、密码输入（可切换显示）；
- Element Plus 表单校验：账号、密码必填，超长/非法输入由后端二次校验；
- 请求期间按钮 loading，避免重复提交；
- 登录失败（密码错误、账号不存在、账号停用、服务异常等）以消息条提示；
- “记住账号”只保存账号到 `localStorage`，**不保存密码**；
- 左上角服务状态徽标定时检测 `/api/health`，点击可手动重试；
- 服务状态徽标会显示“服务运行正常”；后端在线但数据库不可用时显示“数据库连接异常”，后端不可达时显示“服务暂未连接”。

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
  ├─ 令牌有效：接口返回数据
  └─ 令牌缺失/无效/过期：RestAuthenticationEntryPoint 返回 401 JSON
```

补充说明：

- 后端为无状态认证，不创建 HttpSession；`POST /api/auth/logout` 只是语义接口，前端负责清除本地令牌，服务端不会保存已签发令牌。
- 退出登录后，如果 JWT 尚未过期，直接拿旧令牌请求仍可能通过；这是纯无状态 JWT 的已知限制。若后续需要“立即失效”，可以增加令牌黑名单、令牌版本号或改用短期令牌 + 刷新令牌方案。
- 每个需要登录的请求都会回查数据库中的 `status`，因此账号被停用或删除后，旧令牌会立即失效。
- 修改密码目前不会使已签发令牌立即失效（同样受无状态方案限制）。
- 统一错误提示：账号不存在与密码错误都返回“账号或密码错误”，避免账号枚举；停用账号返回“账号已被停用，请联系管理员”。
- 用户实体包含密码字段，但接口只返回 `UserInfo` DTO，不包含密码或密码密文。
- 角色已写入 Spring Security 权限（`ROLE_ADMIN` / `ROLE_STUDENT` / `ROLE_WORKER`），`@EnableMethodSecurity` 已开启，后续阶段可以直接使用 `@PreAuthorize` 做角色控制。

### 6.3 前端路由与会话保护

- `/dashboard` 需要登录；未登录访问时跳转 `/login?redirect=/dashboard`。
- 页面刷新后，路由守卫会调用 `GET /api/auth/me` 校验令牌；无效则清理并回到登录页。
- 登录成功后支持通过 `redirect` 参数回跳原页面；`resolveSafeRedirect` 只允许站内路径，避免开放重定向。
- 接口返回 401 时（登录接口除外），Axios 响应拦截器会清理本地登录态并跳转 `/login?expired=1`；登录页显示“登录状态已过期，请重新登录”的提示后，会清理 `expired` 参数并保留 `redirect` 以便重新登录后回跳。
- 已登录用户访问 `/login` 会自动回到工作台。
- 未知路径显示 404 页面。

### 6.4 工作台

- 问候语按当前时间变化，展示当前用户的姓名和角色；
- **账号信息**卡片：登录账号、手机号、宿舍楼、房间号（仅学生显示）、邮箱、最近登录时间；
- **系统连接**卡片：每 30 秒调用 `/api/health`，分别显示后端服务状态与数据库连接状态；支持“重新检测”；
- **后续开发路线**卡片：展示报修—派单—维修—评价四个后续模块，明确标记为“待开发”；
- 移动端适配：窄屏下侧边栏收起为抽屉，卡片改为单列布局。

---

## 7. 数据库设计

### 7.1 当前实例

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

### 7.2 `sys_user` 表

| 字段 | 类型 | 约束 / 说明 |
| --- | --- | --- |
| `id` | `BIGINT` | 主键，自增 |
| `username` | `VARCHAR(50)` | 登录账号（管理员账号 / 学号 / 维修员工号），唯一 |
| `password` | `VARCHAR(100)` | BCrypt 密文，禁止明文存储 |
| `real_name` | `VARCHAR(50)` | 真实姓名 |
| `role` | `VARCHAR(20)` | `ADMIN` / `STUDENT` / `WORKER` |
| `phone` | `VARCHAR(20)` | 手机号 |
| `email` | `VARCHAR(100)` | 邮箱 |
| `gender` | `TINYINT` | 0 未知，1 男，2 女 |
| `building_name` | `VARCHAR(50)` | 学生所在宿舍楼 |
| `room_no` | `VARCHAR(20)` | 学生所在房间号 |
| `status` | `TINYINT` | 1 启用，0 停用 |
| `last_login_time` | `DATETIME` | 最近登录时间，登录成功时更新 |
| `create_time` | `DATETIME` | 创建时间 |
| `update_time` | `DATETIME` | 更新时间，自动维护 |

索引与约束：

- 唯一索引 `uk_sys_user_username (username)`；
- 普通索引 `idx_sys_user_role_status (role, status)`；
- `CHECK` 约束：角色只能是 `ADMIN/STUDENT/WORKER`，性别只能是 0/1/2，状态只能是 0/1（MySQL 8.0.16+ 生效）。

### 7.3 SQL 脚本

| 文件 | 用途 |
| --- | --- |
| `sql/dorm_repair.sql` | 创建数据库、`sys_user` 表，写入演示账号（使用 `INSERT IGNORE`，可重复执行） |
| `sql/create_app_user.sql` | 创建 `dorm_app` 账号并授予 `dorm_repair.*` 的最小业务权限；会重置为默认本地密码，仅建议在本地初始化时执行 |
| `scripts/setup-local-mysql.ps1` | 初始化独立 MySQL 实例并自动执行以上 SQL，同时保存本地 root 密码 |

演示账号的密码均以 BCrypt 密文写入 SQL（管理员 `admin123`、其余演示账号 `123456`）。修改默认密码后，如需重新生成密文，可借助 Spring Security 的 `BCryptPasswordEncoder`。

### 7.4 重置数据库

仅开发环境需要时：

1. 停止后端；
2. 在 MySQL 中删除 `dorm_repair` 数据库，再重新执行 `sql/dorm_repair.sql`（或先删库再执行 `sql/create_app_user.sql`）；
3. 重新启动后端。

如果要彻底重建项目独立 MySQL 实例：先执行 `scripts/stop-local-mysql.ps1`，确认实例已停止后，再删除 `.local\mysql` 目录并重新执行 `setup-local-mysql.ps1`。**这会丢失所有本地数据，请先确认不需要保留。**

---

## 8. 接口说明

### 8.1 约定

- 基础地址：`http://127.0.0.1:8080/api`（前端开发环境通过 Vite 代理以同源 `/api` 访问）；
- 请求与响应均为 JSON（UTF-8）；
- 统一响应结构：

  ```json
  { "code": 200, "message": "提示信息", "data": {} }
  ```

- HTTP 状态码与业务 `code` 保持一致：成功为 200，参数错误为 400，未登录/认证失败为 401，无权限为 403，不存在为 404，服务异常为 500/503。
- 需要登录的接口在请求头携带：`Authorization: Bearer <token>`。

### 8.2 接口列表

| 方法 | 路径 | 是否需要登录 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/health` | 否 | 后端与数据库健康检查；数据库异常时返回 503，`data` 中带降级信息 |
| POST | `/api/auth/login` | 否 | 账号密码登录，返回 JWT 与用户信息 |
| GET | `/api/auth/me` | 是 | 获取当前登录用户信息，用于刷新页面后恢复会话 |
| POST | `/api/auth/logout` | 是 | 退出登录语义接口；JWT 无状态，前端清空本地令牌 |

可直接导入 `docs/api-examples.http` 到 VS Code REST Client 或 JetBrains HTTP Client 进行调试。

### 8.3 登录示例

请求：

```http
POST /api/auth/login
Content-Type: application/json

{
  "username": "20241001",
  "password": "123456"
}
```

成功响应（HTTP 200）：

```json
{
  "code": 200,
  "message": "登录成功",
  "data": {
    "token": "eyJhbGciOiJIUzM4NCJ9...",
    "tokenType": "Bearer",
    "expiresIn": 28800,
    "user": {
      "id": 2,
      "username": "20241001",
      "realName": "林晓雨",
      "role": "STUDENT",
      "roleName": "学生",
      "phone": "13800001001",
      "email": "linxiaoyu@dormrepair.local",
      "gender": 2,
      "buildingName": "1号楼",
      "roomNo": "203",
      "status": 1,
      "lastLoginTime": "2026-12-26 18:32:40",
      "createTime": "2026-12-26 18:00:19"
    }
  }
}
```

> 以上 token 仅为示意，实际令牌每次登录都会变化。

失败示例：

```json
{ "code": 401, "message": "账号或密码错误", "data": null }
```

```json
{ "code": 400, "message": "请输入账号", "data": null }
```

```json
{ "code": 503, "message": "数据库连接异常，请稍后重试", "data": { "service": "dorm-repair-api", "timestamp": "2026-12-26T18:33:26", "status": "DOWN", "database": "DOWN" } }
```

### 8.4 健康检查

`GET /api/health` 不需要令牌，同时检测后端进程与数据库：

- 正常时返回 HTTP 200，`data.status = "UP"`、`data.database = "UP"`；
- 数据库不可用时返回 HTTP 503，同时保留 `data.service = "dorm-repair-api"`，前端据此区分“后端不可达”和“后端在线但数据库连接异常”。
- 该接口用于登录页/工作台状态展示，不暴露 SQL、连接串等内部细节。

### 8.5 退出登录说明

`POST /api/auth/logout` 需要有效令牌，返回：

```json
{ "code": 200, "message": "已退出登录", "data": null }
```

服务端不保存会话；前端调用成功（或失败）后都会清理本地令牌并跳转登录页。再次使用旧令牌访问时，在令牌过期前仍可能成功——如后续需要“退出即失效”，可在第二阶段加入服务端令牌撤销机制。

---

## 9. 配置项

### 9.1 后端（`backend/src/main/resources/application.yml`）

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | 后端 HTTP 端口 |
| `DB_URL` | `jdbc:mysql://127.0.0.1:3307/dorm_repair?...` | JDBC 连接串 |
| `DB_USERNAME` | `dorm_app` | 数据库账号 |
| `DB_PASSWORD` | `DormRepair@3307` | 数据库密码（本地开发默认值） |
| `JWT_SECRET` | 仓库内的 Base64 开发密钥 | JWT HMAC 密钥，Base64 编码且解码后至少 32 字节 |
| `JWT_EXPIRATION_MS` | `28800000` | 令牌有效期（毫秒），默认 8 小时 |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | 允许跨源访问的前端 Origin，逗号分隔 |

修改方式：在启动后端的终端设置环境变量，例如：

```powershell
$env:DB_PASSWORD = 'your-password'
$env:JWT_SECRET = '<Base64 编码、解码后至少 32 字节的新密钥>'
powershell -ExecutionPolicy Bypass -File .\scripts\start-backend.ps1
```

或者直接编辑 `application.yml`（修改前请确认不要提交真实生产密钥）。生产环境务必通过环境变量覆盖 JWT 密钥与数据库密码。

### 9.2 前端

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `VITE_API_BASE_URL` | `/api` | 浏览器请求后端的基础地址；前后端不同源时设为完整地址，如 `http://127.0.0.1:8080/api` |
| `VITE_API_PROXY_TARGET` | `http://127.0.0.1:8080` | Vite 开发代理转发目标 |

使用方式：复制 `frontend/.env.example` 为 `.env.local` 后修改，重启 `npm run dev` 生效。

Vite 开发服务器把 `/api` 代理到后端，所以开发时浏览器看到的是同源请求，不涉及 CORS；同时后端仍配置了 CORS 白名单，便于前后端分离部署或直接调试后端接口。

### 9.3 生产部署提示（后续阶段）

当前第一阶段以本地开发为主，前端使用 Vite 开发服务器。部署到服务器时，可：

- 执行 `npm run build` 生成 `frontend/dist`，由 Nginx 等静态服务器托管；
- 将 `/api` 反向代理到 Spring Boot 后端；
- 配置 `CORS_ALLOWED_ORIGINS`（如果前后端不同源）；
- 使用 HTTPS、更改默认数据库密码与 `JWT_SECRET`、移除演示账号与登录页演示账号卡片。

---

## 10. 项目结构

```text
Dorm-Repair-Request/
├── backend/                              # Spring Boot 后端
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/dormrepair/
│       │   ├── DormRepairApplication.java
│       │   ├── common/                   # ApiResponse、BusinessException
│       │   ├── config/SecurityConfig.java # 无状态安全、CORS、PasswordEncoder
│       │   ├── controller/               # AuthController、HealthController
│       │   ├── dto/                      # LoginRequest、LoginResponse、UserInfo
│       │   ├── entity/User.java          # sys_user 实体
│       │   ├── exception/                # GlobalExceptionHandler
│       │   ├── mapper/UserMapper.java    # MyBatis Mapper 接口
│       │   ├── security/                 # JWT 过滤器/提供器、UserDetails、401/403 处理器
│       │   └── service/AuthService.java  # 登录与当前用户查询
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── mapper/UserMapper.xml     # MyBatis XML SQL
│       └── test/java/.../JwtTokenProviderTest.java
├── frontend/                             # Vue 3 前端
│   ├── package.json / package-lock.json
│   ├── vite.config.js                    # 别名、开发代理、构建配置
│   ├── index.html
│   ├── .env.example
│   └── src/
│       ├── main.js / App.vue
│       ├── api/                          # Axios 实例、认证接口、健康检查接口
│       ├── components/BrandMark.vue      # 品牌 Logo
│       ├── layouts/MainLayout.vue        # 侧边栏 + 顶栏 + 内容区
│       ├── router/index.js               # 路由表与登录守卫
│       ├── stores/auth.js                # Pinia 登录态
│       ├── styles/main.css               # 主题变量与基础样式
│       ├── utils/                        # 本地存储、时间格式化、安全回跳
│       └── views/                        # 登录页、工作台、404 页面
├── sql/
│   ├── dorm_repair.sql                   # 建库、建表、种子账号
│   └── create_app_user.sql               # 应用数据库账号
├── scripts/
│   ├── setup-local-mysql.ps1             # 初始化并启动项目独立 MySQL
│   ├── start-local-mysql.ps1             # 启动项目独立 MySQL
│   ├── stop-local-mysql.ps1              # 关闭项目独立 MySQL
│   ├── start-backend.ps1                 # 启动后端（当前终端）
│   ├── start-frontend.ps1                # 启动前端（当前终端）
│   └── start-all.ps1                     # 一键启动三个服务
├── docs/
│   ├── api-examples.http                 # 接口调试示例
│   └── screenshots/                      # 界面截图
├── .local/                               # 本地运行数据（Git 忽略）
│   ├── mysql/                            # 独立实例数据、配置、日志、root 密码文件
│   ├── m2repo/                           # 本地 Maven 缓存（仅当前构建环境使用）
│   ├── npm-cache/                        # 本地 npm 缓存
│   └── screenshots/                      # 联调过程截图
├── .gitignore
└── README.md
```

---

## 11. 验证记录

以下验证均在当前工作区实际执行：

| 验证项 | 结果 |
| --- | --- |
| MySQL 独立实例初始化、建库、种子用户 | 通过；应用账号 `dorm_app` 可查询 5 个用户 |
| 在独立测试目录对新实例从零初始化（端口 3308） | 通过；验证后清理 |
| 重复执行本地 MySQL 初始化脚本 | 通过；表和数据未重复、未丢失 |
| 停止/启动本地 MySQL 脚本 | 通过；关闭后数据库健康检查返回 503，重启后恢复 200 |
| 后端单元测试 `mvn test` | 通过，4 个测试，0 失败 |
| 后端 `mvn package` | 通过，生成可执行 JAR |
| 前端 `npm run build` | 通过，构建产物生成于 `frontend/dist` |
| 健康检查 `/api/health`（数据库正常/断开） | 通过；分别返回 200 UP 与 503 DOWN |
| 三种角色登录（学生、管理员、维修员） | 通过；角色、角色名称、用户信息均正确 |
| 错误密码、未知账号 | 均返回 401 且提示一致，避免账号枚举 |
| 空账号/空密码参数校验 | 返回 400 及对应提示 |
| 非法 JSON 请求体 | 返回 400 |
| 未携带/伪造令牌访问 `/api/auth/me` | 返回 401 |
| 令牌访问 `/api/auth/me` | 返回 200 及当前用户信息 |
| 登出接口（带/不带令牌） | 带令牌返回 200；不带令牌返回 401 |
| 不存在的已认证接口路径 | 返回 404 JSON |
| CORS：允许来源预检 / 未知来源预检 | 分别通过 / 返回 403 |
| 浏览器实际登录流程（无头 Edge） | 点击演示账号 → 登录跳转工作台；问候语、角色、系统状态“在线/已连接”显示正确 |
| 浏览器路由守卫 | 已登录访问 `/login` 回工作台；未登录访问 `/dashboard` 跳转 `/login?redirect=/dashboard`；写入无效令牌访问 `/dashboard` 时 401 被捕获、本地令牌被清除并回到登录页（显示过期提示后清理 `expired` 参数） |
| 浏览器退出登录 | 确认弹窗 → 回到登录页，`localStorage` 令牌已清除 |
| 浏览器控制台 | 正常登录/退出流程未发现 error 或未捕获异常；故意写入无效令牌时浏览器会记录一次 `/api/auth/me` 的 401 网络请求，这是 401 拦截逻辑的预期结果 |
| 移动端 390px 宽度布局 | 登录页、工作台截图检查通过；工作台顶部导航为抽屉式入口 |

> 说明：验证日志、临时脚本和构建产物保留在本地 `.local/`、`backend/target/`、`frontend/dist/` 中，均不纳入版本控制；核心源码、SQL、脚本、文档和截图位于上述项目目录。

---

## 12. 常见问题

**Q1：访问 <http://127.0.0.1:5173> 提示无法连接？**
前端未启动。执行 `scripts\start-frontend.ps1`，或进入 `frontend` 执行 `npm run dev`。

**Q2：登录页一直显示“服务暂未连接”，或登录提示“无法连接到服务器”？**
确认后端已启动，访问 <http://127.0.0.1:8080/api/health> 看返回；确认本地 MySQL 在 3307 端口运行（`scripts\start-local-mysql.ps1`）。如果数据库启动失败，查看 `.local\mysql\logs\mysqld.err`。

**Q3：后端启动时报数据库连接失败？**
- 使用项目独立实例时：先运行 `scripts\start-local-mysql.ps1`，确认 3307 端口监听；
- 使用已有 MySQL 时：检查 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` 是否设置正确，并确认数据库已执行 `sql\dorm_repair.sql`；
- 确认账号密码与 `application.yml` 默认值一致，或通过环境变量覆盖。

**Q4：提示 `Access denied for user 'dorm_app'@'localhost'`？**
项目独立实例可重新执行 `scripts\setup-local-mysql.ps1`，它会将本地 `dorm_app` 密码恢复为默认值 `DormRepair@3307` 并幂等重放 SQL。若你使用的是已有 MySQL，请使用你实际的账号密码，或者执行修改后的 `sql\create_app_user.sql`。

**Q5：8080 或 5173 端口被占用？**
关闭占用端口的进程后重启。后端可用环境变量 `SERVER_PORT` 改端口；前端端口在 `frontend/vite.config.js` 中修改为新的 `port`，并保持 `strictPort`。如果改端口后前端与后端不同源，请在 `CORS_ALLOWED_ORIGINS` 中加入新的前端 Origin。

**Q6：PowerShell 提示“禁止运行脚本”？**
在命令前加上 `-ExecutionPolicy Bypass`；本文所有脚本命令都已带上该参数。

**Q7：执行脚本时出现 `spawn EPERM` 或 esbuild 权限错误？**
这是受限运行环境对子进程/临时目录的限制，不是项目代码问题。在普通的 Windows PowerShell 或终端中运行脚本；如果使用 IDE 内置终端仍然受限，可换用 Windows Terminal。确认 `node -v`、`npm -v` 可用。

**Q8：为什么项目要单独开一个 3307 的 MySQL？**
为了避免影响你本机已有的 MySQL 服务（3306 及其数据），并且不需要知道系统 MySQL 的 root 密码。项目独立实例数据在 `.local\mysql\data`，使用自己的 root 密码文件和应用账号。如果不想使用独立实例，完全可以按第 4.5 节切换到已有 MySQL。

**Q9：刷新页面需要重新登录吗？**
不需要，只要 8 小时有效期内的 JWT 仍有效。刷新后路由守卫会调用 `/api/auth/me` 确认令牌并恢复用户信息；令牌过期或账号被停用则回到登录页。

**Q10：为什么退出后抓包还能用旧 token 调接口？**
第一阶段采用无状态 JWT，服务端不保存 token 黑名单。前端退出已经清理本地令牌；如需“退出即失效”，后续可加入令牌撤销/版本机制。

**Q11：本地 MySQL 的 root 密码文件丢了？**
应用本身不需要 root 密码，日常使用 `dorm_app`。如果确实需要管理员操作但密码丢失，可在停止后端后使用全新数据目录重建本地实例（会丢失本地数据）：先运行 `stop-local-mysql.ps1`，确认实例停止，再删除 `.local\mysql` 并重新运行 `setup-local-mysql.ps1`。不要在未确认目标的情况下删除目录。

---

## 13. 安全说明

本项目当前定位是课程设计/本地开发基础版，已经包含以下基础安全措施：

- 密码使用 BCrypt（cost 10）存储，数据库不保存明文；
- JWT 使用 HMAC 签名，密钥长度不小于 256 位，令牌包含签发/过期时间，默认 8 小时有效；
- 登录失败统一提示账号或密码错误，避免账号枚举；
- Spring Security 采用无状态会话、关闭表单登录/HTTP Basic/CSRF（因为令牌在 Authorization 请求头，不使用 Cookie 会话）；
- 未认证请求返回 JSON 401，而不是重定向到 HTML 登录页；
- 接口使用 Bean Validation 做参数校验，全局异常处理不向前端暴露堆栈；
- 密码字段不会出现在任何 API 响应中；
- 前端路由守卫和 401 拦截器防止未登录访问受保护页面；
- 默认 CORS 白名单仅包含本地 5173 端口。

**投入正式使用前需要调整：**

1. 修改数据库密码和 `JWT_SECRET`，不要使用仓库/脚本中的本地开发默认值；
2. 删除或禁用演示账号，移除登录页“演示账号”快捷填入模块；
3. 启用 HTTPS；
4. 按部署域名收紧 `CORS_ALLOWED_ORIGINS`；
5. 增加登录失败限流、密码找回、管理员重置密码、操作审计与令牌撤销机制；
6. 对上传的报修图片做类型、大小与存储隔离（后续功能）。

---

## 14. 后续阶段规划

| 阶段 | 计划内容 |
| --- | --- |
| 第二阶段 | 报修业务：故障分类、报修申请、图片上传、我的报修列表与详情、报修进度查询 |
| 第三阶段 | 工单流转：管理员审核/派单、维修员接单、维修处理记录、完工提交 |
| 第四阶段 | 完工确认与评价、消息通知、管理员用户与楼栋管理、统计看板 |
| 工程增强 | 接口自动化测试、Swagger/OpenAPI 文档、Docker 化部署、日志与审计、按需引入 Element Plus、令牌撤销/刷新机制 |

当前数据库仅为第一阶段设计了 `sys_user` 表；后续表（如 `repair_order`、`repair_category` 等）将在对应阶段通过增量 SQL 脚本补充，并继续沿用 MyBatis XML 的持久层方式。
