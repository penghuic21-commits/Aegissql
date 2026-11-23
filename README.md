# AegisSQL · 企业级安全 AI 数据分析平台

**AegisSQL** 是一套面向多租户企业场景的安全 AI 数据分析平台（Text-to-SQL Agent）。项目采用 **Java (Spring Boot WebFlux) + Python (FastAPI & LangGraph) + 原生 Web 工作台** 的协同架构，将大语言模型的自然语言分析能力与企业级 AST 语法树安全校验、多租户行级数据隔离、只读执行沙盒以及全链路审计有机结合，确保 AI 生成的每一条 SQL 都在严格受控的安全边界内运行。

---

## 核心特性

### 1. AST 级 SQL 只读安全沙盒 (`sql_guard`)
- **严格单语句只读限制**：基于 `SQLGlot` 解析 MySQL 抽象语法树（AST），仅允许单条 `SELECT` 查询，彻底拦截 `INSERT`、`UPDATE`、`DELETE`、`DROP`、`ALTER`、`GRANT` 等写操作与 DDL/DCL 语句。
- **系统库与敏感特性封禁**：禁止访问 `information_schema`、`mysql`、`performance_schema`、`sys` 等系统库；拦截 MySQL 可执行注释（`/*! ... */`）、系统/用户变量读写及带库限定名的函数调用。
- **函数黑白名单机制**：显式阻断 `SLEEP`、`BENCHMARK`、`LOAD_FILE`、`GET_LOCK` 等高危函数，仅放行安全的聚合、字符串、数值、日期及条件表达式函数。
- **结果集行数强制限流**：AST 层自动注入或改写顶层 `LIMIT`（上限 `500` 行），配合 JDBC 沙盒层 `maxRows=500` 与 `queryTimeout=3s`，防止慢查询与大结果集拖垮数据库。

### 2. 多租户自动行级隔离 (`tenant_guard`)
- **基于可信元数据的 AST 改写**：大模型生成 SQL 时无需感知租户过滤逻辑，系统根据管控库中配置的表访问类型（`TENANT` 租户私有表 / `GLOBAL` 全局公共表）自动对 AST 注入租户隔离条件。
- **多表关联精准加锁**：
  - 主表为 `TENANT` 表时，自动在 `WHERE` 子句追加 `table.tenant_id = '<当前租户ID>'`；
  - `INNER JOIN` / `LEFT JOIN` 关联表为 `TENANT` 表时，自动在对应 `ON` 子句追加租户约束，支持 `TENANT` 表与 `GLOBAL` 公共表安全混查；
  - 严格校验查询中所有表均具备可信元数据，防止未登记表绕过权限控制。

### 3. LangGraph 智能自愈与结果解读工作流
- **全流程有向图编排**：构建 `generate_sql` → `validate_sql` → `execute_sql` → `check_result_quality` → `explain_query_result` 状态图。
- **SQL 执行异常自动自愈**：当沙盒执行捕获可恢复的 MySQL 语法或字段异常（如错误码 `1052`、`1054`、`1055`、`1064`、`1066`、`1111`、`1146`、`1305`）时，自动携带诊断上下文回退至 `generate_sql` 节点重写修正（支持配置最大重试次数 `maxRetries`）。
- **质量检测与自然语言解读**：自动检测空结果或 `500` 行截断警告，并抽取结果样本（最多 20 行）生成简洁准确的中文数据分析解读。

### 4. 企业级网关管控与全链路审计
- **JWT 租户身份强校验**：基于 Spring Security OAuth2 Resource Server（HMAC-SHA256），强制校验 `tenant_id` 与 `tenant_code`，并以服务端 JWT 声明覆盖客户端请求，杜绝越权伪造。
- **数据源凭证 AES-256-GCM 加密**：多租户业务数据源的 JDBC URL、用户名、密码均通过 `AES/GCM/NoPadding`（随机 12 字节 IV + 128 位认证标签）加密落库，运行时动态解密构建连接级 `ReadOnly` 数据源。
- **Redisson 会话级分布式锁**：防止同一会话（`sessionId`）并发重复提交重度查询。
- **全链路异步审计日志**：基于全局 `traceId` 记录原始问题、命中表清单、AI 初稿 SQL、安全加锁后 SQL、自愈重试次数、执行耗时、返回行数、质量警告及最终状态。

### 5. 可视化交互工作台
- 内置响应式单页应用（支持由 Spring Boot 静态资源直接托管或独立部署）：
  - 一键签发本地演示 JWT Token 并实时解析 Claims；
  - 在线管理加密数据源凭证与测试只读连接；
  - **AI 初稿 SQL vs 安全加锁 SQL** 左右对比视图；
  - 结果明细表格渲染、一键复制 JSON / 导出 CSV、会话历史快照以及**离线演示模拟模式**。

---

## 系统架构与工作流

```mermaid
flowchart TB
    subgraph Frontend["前端分析工作台 (Frontend)"]
        UI["Web 控制台 (index.html / app.js)"]
    end

    subgraph JavaBackend["Java 管控与安全沙盒网关 (Spring Boot 3 + WebFlux :8080)"]
        Auth["Spring Security JWT 鉴权\n(校验 tenant_id / tenant_code)"]
        Lock["Redisson 会话分布式锁\n(SessionLockService)"]
        Meta["Schema 元数据与数据源管理\n(AES-256-GCM 凭证加解密)"]
        Audit["全链路异步审计服务\n(AsyncAuditService)"]
        Sandbox["JDBC 只读执行沙盒\n(readOnly=true / timeout=3s / maxRows=500)"]
    end

    subgraph PythonBackend["Python AI 智能体服务 (FastAPI + LangGraph :8000)"]
        Gen["1. SQL 生成节点\n(generate_sql / 阿里云百炼 Qwen)"]
        Val["2. AST 安检与租户加锁\n(sql_guard + tenant_guard)"]
        Exec["3. 远程沙盒执行节点\n(execute_sql)"]
        Retry["自愈重试路由\n(prepare_retry)"]
        Qual["4. 结果质量检查\n(check_result_quality)"]
        Exp["5. 自然语言结果解读\n(explain_query_result)"]
    end

    subgraph Storage["数据与基础设施层"]
        ControlDB[("MySQL 管控库\n(aegissql)")]
        TenantDB[("MySQL 租户业务库\n(aegissql_demo)")]
        Redis[("Redis\n(分布式会话锁)")]
    end

    UI -->|"1. Bearer JWT + 自然语言提问 (SSE)"| Auth
    Auth --> Lock
    Auth --> Meta
    Meta -->|"读取数据源配置与表元数据"| ControlDB
    Auth -->|"2. 注入可信租户上下文与 Schema (X-Internal-Token)"| Gen
    Gen --> Val
    Val -->|"校验通过"| Exec
    Exec -->|"3. 回调内部沙盒 /internal/sql/execute"| Sandbox
    Sandbox -->|"只读查询"| TenantDB
    Exec -->|"可恢复 SQL 错误 & 未超重试上限"| Retry
    Retry --> Gen
    Exec -->|"执行成功"| Qual
    Qual --> Exp
    Exp -->|"4. SSE 流式返回分析结果"| Auth
    Auth -->|"5. 异步落库全链路日志"| Audit
    Audit --> ControlDB
    Lock --> Redis
```

---

## 技术栈

| 模块 | 核心技术与组件 |
| :--- | :--- |
| **Java 后端 (`backend-java`)** | Java 17、Spring Boot 3.5.16、Spring WebFlux (Reactive / SSE)、Spring Security OAuth2 Resource Server (JWT)、MyBatis 3.0.5、Redisson 3.50.0、MySQL Connector/J、AES-256-GCM |
| **Python 后端 (`backend-python`)** | Python 3.10+、FastAPI、Uvicorn、LangGraph、LangChain OpenAI (兼容阿里云百炼 DashScope API)、SQLGlot (MySQL AST 解析与改写)、HTTPX、Pydantic Settings |
| **前端工作台 (`frontend`)** | 原生 HTML5、CSS3 (响应式双栏工作台布局)、Vanilla JavaScript (Fetch SSE 流式解析、JWT 解析、CSV/JSON 导出、离线演示模拟) |
| **数据与中间件** | MySQL 8.0+ (管控库 `aegissql` + 演示业务库 `aegissql_demo`)、Redis 6.0+ |

---

## 目录结构

```text
AegisSQL/
├── backend-java/                                # Java 管控网关与只读沙盒服务
│   ├── pom.xml                                  # Maven 依赖与构建配置
│   ├── sql/
│   │   ├── init.sql                             # 管控库核心表结构初始化脚本
│   │   └── demo-data.sql                        # 演示租户、表元数据及测试数据脚本
│   └── src/
│       ├── main/
│       │   ├── java/com/aegissql/
│       │   │   ├── config/                      # Security (JWT/CORS)、Redisson、异步线程池配置
│       │   │   ├── controller/                  # Agent SSE 接口、内部 SQL 沙盒接口、本地调试接口
│       │   │   ├── dto/                         # 请求与表结构数据传输对象
│       │   │   ├── entity/                      # 数据源配置、Schema 元数据、审计日志实体
│       │   │   ├── exception/                   # SQL 沙盒执行异常与全局异常处理
│       │   │   ├── mapper/                      # MyBatis Mapper 接口
│       │   │   ├── service/                     # 核心业务服务及实现 (加密、连接管理、审计、锁)
│       │   │   └── util/                        # 全局 TraceId 生成器
│       │   └── resources/
│       │       ├── application.yaml             # 主配置文件
│       │       ├── application-local.yaml       # 本地开发环境配置 (MySQL / Redis / 密钥)
│       │       ├── mapper/                      # MyBatis XML 映射文件
│       │       └── static/                      # 内置前端静态资源 (与 frontend/ 同步)
│       └── test/                                # 单元测试 (JWT 与数据源 Mapper 测试)
│
├── backend-python/                              # Python LangGraph 智能体与 SQL 安全校验服务
│   ├── main.py                                  # FastAPI 应用入口
│   ├── requirements.txt                         # Python 依赖清单
│   ├── .env.example                             # 环境变量配置模板
│   ├── app/
│   │   ├── agents/                              # LangGraph 状态图与节点实现
│   │   │   ├── state.py                         # AgentState 状态定义
│   │   │   ├── graph.py                         # LangGraph 工作流编排与结果解读
│   │   │   ├── sql_generator.py                 # Text-to-SQL 生成与错误自愈提示词构建
│   │   │   ├── sql_validator.py                 # AST 只读校验与租户过滤条件注入节点
│   │   │   └── execute_sql.py                   # 调用 Java 只读沙盒执行 SQL 节点
│   │   ├── api/
│   │   │   └── agent.py                         # /api/agent/analyze SSE 流式分析接口
│   │   ├── core/
│   │   │   ├── config.py                        # Pydantic 全局配置管理
│   │   │   ├── llm.py                           # 大语言模型客户端初始化
│   │   │   ├── sql_guard.py                     # SQLGlot 只读安全校验与 LIMIT 限流器
│   │   │   └── tenant_guard.py                  # 多租户 WHERE / JOIN ON 条件 AST 注入器
│   │   ├── schemas/                             # 请求与响应 Pydantic 模型
│   │   └── services/                            # Java 沙盒 HTTP 客户端与元数据服务
│   └── tests/
│       └── test_tenant_guard.py                 # 租户隔离与 AST 安全校验单元测试
│
└── frontend/                                    # 独立前端工作台源码
    ├── index.html                               # 工作台页面结构
    ├── styles.css                               # 界面样式表
    └── app.js                                   # 核心交互逻辑 (SSE 解析、Token 管理、离线演示)
```

---

## 快速开始

### 1. 环境准备
- **JDK**：Java 17+
- **Maven**：3.8+
- **Python**：3.10+
- **MySQL**：8.0+（本地运行于 `3306` 端口）
- **Redis**：6.0+（本地运行于 `6379` 端口）

### 2. 初始化数据库

1. 执行管控库建表脚本 [backend-java/sql/init.sql](file:///D:/pycode/AegisSQL/backend-java/sql/init.sql)，创建 `aegissql` 管控数据库及 3 张核心表（`aegis_datasource_config`、`aegis_schema_metadata`、`aegis_query_audit_log`）。
2. 创建演示业务数据库 `aegissql_demo` 及业务表（`users`、`orders`、`sys_config`），随后执行 [backend-java/sql/demo-data.sql](file:///D:/pycode/AegisSQL/backend-java/sql/demo-data.sql) 初始化演示租户元数据与测试数据：

```sql
CREATE DATABASE IF NOT EXISTS aegissql_demo DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE aegissql_demo;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    username VARCHAR(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS sys_config (
    id BIGINT PRIMARY KEY,
    config_key VARCHAR(100),
    config_value VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS orders (
    id BIGINT PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    config_id BIGINT,
    order_amount DECIMAL(12,2),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);
```

```bash
mysql -u root -p < backend-java/sql/init.sql
mysql -u root -p < backend-java/sql/demo-data.sql
```

### 3. 配置并启动 Python 智能体服务 (`backend-python`)

1. 进入 `backend-python` 目录并安装依赖：

```bash
cd backend-python
pip install -r requirements.txt
```

2. 复制 `.env.example` 为 `.env`，并补充内部通信令牌与阿里云百炼（DashScope）配置（其中 `INTERNAL_API_TOKEN` 需与 Java 端 `aegissql.python.internal-token` 保持一致）：

```env
APP_NAME=AegisSQL
APP_ENV=development
APP_HOST=127.0.0.1
APP_PORT=8000
LOG_LEVEL=INFO

# 内部服务通信凭证（需与 Java 后端配置一致）
INTERNAL_API_TOKEN= your_internal_token_here
JAVA_BASE_URL=http://localhost:8080

# 阿里云百炼大模型配置
DASHSCOPE_API_KEY=sk-xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
DASHSCOPE_BASE_URL=https://dashscope.aliyuncs.com/compatible-mode/v1
DASHSCOPE_MODEL=qwen3.8-max-0902
```

3. 启动 Python 服务（默认监听 `http://127.0.0.1:8000`）：

```bash
python main.py
```

### 4. 配置并启动 Java 管控网关 (`backend-java`)

1. 检查 [backend-java/src/main/resources/application-local.yaml](file:///D:/pycode/AegisSQL/backend-java/src/main/resources/application-local.yaml) 中的 MySQL、Redis 连接信息及密钥配置：
   - `aegissql.python.base-url`：Python 服务地址（默认 `http://localhost:8000`）
   - `aegissql.python.internal-token`：内部通信 Token（与 Python `.env` 中 `INTERNAL_API_TOKEN` 一致）
   - `aegissql.security.jwt.secret`：Base64 编码的 JWT 签名密钥（至少 32 字节）
   - `aegissql.security.datasource-encryption-key`：Base64 编码的 32 字节 AES-256 密钥
2. 使用 `local` Profile 启动 Spring Boot 服务（默认监听 `http://localhost:8080`）：

```bash
cd backend-java
mvn spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=local"
```

### 5. 访问可视化工作台

- **方式一（内置托管，推荐）**：直接用浏览器访问 `http://localhost:8080/`。
- **方式二（独立静态服务）**：通过任意静态服务器打开 [frontend/index.html](file:///D:/pycode/AegisSQL/frontend/index.html)，在页面顶部网关地址栏填写 `http://localhost:8080`。

**工作台操作流程：**
1. 点击左侧 **「一键签发演示 Token」** 获取 `tenant_001` (`company_001`) 的演示 JWT；
2. 展开左侧 **「数据源凭证管理」**，填入本地 `aegissql_demo` 数据库连接信息，点击 **「保存加密凭证」** 并 **「测试只读连接」**；
3. 选择左侧快捷提问或输入自然语言问题（例如：`查询所有用户的姓名及其订单金额明细`），点击 **「发起 AI 安全分析」**；
4. 若尚未配置数据库或大模型 Key，也可直接点击 **「离线演示模拟」** 体验完整的租户加锁对比与高危 SQL 拦截效果。

---

## 核心 API 接口一览

### Java 管控网关 (`:8080`)

| 方法 | 路径 | 鉴权方式 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/health` | 公开 | 检查 Java 网关服务健康状态 |
| `POST` | `/dev/auth/token` | 公开 (`local` Profile) | 签发本地演示租户 JWT (`user_001` / `tenant_001` / `company_001`) |
| `POST` | `/dev/datasources/{id}/credentials` | Bearer JWT (`local` Profile) | 使用 AES-256-GCM 加密并保存指定数据源的 JDBC 连接凭证 |
| `POST` | `/dev/datasources/{id}/test-connection` | Bearer JWT (`local` Profile) | 解密数据源凭证并测试只读数据库连接 |
| `POST` | `/api/query` | Bearer JWT | 预检会话级 Redisson 分布式锁并创建初始审计记录 |
| `POST` | `/api/agent/analyze` | Bearer JWT | **核心分析入口**：校验租户与数据源权限、组装表元数据、调用 Python 智能体并通过 `text/event-stream` (SSE) 返回结果与落库审计日志 |
| `POST` | `/internal/sql/execute` | `X-Internal-Token` | 供 Python 智能体回调的内部只读 SQL 沙盒执行接口 |

### Python 智能体服务 (`:8000`)

| 方法 | 路径 | 鉴权方式 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/health` | 公开 | 检查 Python 智能体服务健康状态 |
| `POST` | `/api/agent/analyze` | 内部调用 | 运行 LangGraph 智能体工作流并以 SSE 流式推送 `result` / `error` 事件 |

---

## 测试验证

### 运行 Python 租户安全与 AST 校验测试
[backend-python/tests/test_tenant_guard.py](file:///D:/pycode/AegisSQL/backend-python/tests/test_tenant_guard.py) 覆盖了单表查询、多表 `JOIN`、租户表与全局表混查、非法写操作拦截、未授权表拦截等核心安全用例：

```bash
cd backend-python
python -m unittest discover -s tests
```

### 运行 Java 后端单元测试

```bash
cd backend-java
mvn test
```
