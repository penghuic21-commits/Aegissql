/**
 * AegisSQL 前端交互工作台脚本
 * 负责网关健康检查、JWT 演示签发与解析、数据源管理、SSE 智能体流式分析及离线演示。
 */

(() => {
    "use strict";

    const STORAGE_KEYS = {
        gatewayUrl: "aegissql_gateway_url",
        jwtToken: "aegissql_jwt_token"
    };

    /** 全局运行状态 */
    const state = {
        isAnalyzing: false,
        timerHandle: null,
        startTimestamp: 0,
        currentResult: null,
        history: []
    };

    /** 页面常用 DOM 元素引用 */
    const dom = {
        gatewayUrl: document.getElementById("gatewayUrl"),
        checkHealthBtn: document.getElementById("checkHealthBtn"),
        healthBadge: document.getElementById("healthBadge"),
        healthText: document.getElementById("healthText"),
        tenantSummary: document.getElementById("tenantSummary"),

        issueTokenBtn: document.getElementById("issueTokenBtn"),
        clearTokenBtn: document.getElementById("clearTokenBtn"),
        jwtToken: document.getElementById("jwtToken"),
        tokenStatusTag: document.getElementById("tokenStatusTag"),
        jwtClaimsBox: document.getElementById("jwtClaimsBox"),
        claimSub: document.getElementById("claimSub"),
        claimTenantId: document.getElementById("claimTenantId"),
        claimTenantCode: document.getElementById("claimTenantCode"),
        claimExp: document.getElementById("claimExp"),

        datasourceId: document.getElementById("datasourceId"),
        maxRetries: document.getElementById("maxRetries"),
        sessionId: document.getElementById("sessionId"),
        regenSessionBtn: document.getElementById("regenSessionBtn"),
        testSessionLockBtn: document.getElementById("testSessionLockBtn"),
        sessionLockHint: document.getElementById("sessionLockHint"),

        jdbcUrl: document.getElementById("jdbcUrl"),
        dbUsername: document.getElementById("dbUsername"),
        dbPassword: document.getElementById("dbPassword"),
        saveCredentialsBtn: document.getElementById("saveCredentialsBtn"),
        testConnectionBtn: document.getElementById("testConnectionBtn"),
        datasourceActionResult: document.getElementById("datasourceActionResult"),

        questionInput: document.getElementById("questionInput"),
        analyzeBtn: document.getElementById("analyzeBtn"),
        analyzeBtnText: document.getElementById("analyzeBtnText"),
        mockDemoBtn: document.getElementById("mockDemoBtn"),
        progressStatus: document.getElementById("progressStatus"),
        progressText: document.getElementById("progressText"),
        elapsedTimer: document.getElementById("elapsedTimer"),

        emptyState: document.getElementById("emptyState"),
        resultContent: document.getElementById("resultContent"),
        resStatusBadge: document.getElementById("resStatusBadge"),
        resTraceIdBtn: document.getElementById("resTraceIdBtn"),
        resTraceId: document.getElementById("resTraceId"),
        resRetryCount: document.getElementById("resRetryCount"),
        resRowCount: document.getElementById("resRowCount"),
        resDuration: document.getElementById("resDuration"),
        resSelectedTables: document.getElementById("resSelectedTables"),

        errorBanner: document.getElementById("errorBanner"),
        resErrorCode: document.getElementById("resErrorCode"),
        resErrorMessage: document.getElementById("resErrorMessage"),
        warningsBanner: document.getElementById("warningsBanner"),
        resWarningsList: document.getElementById("resWarningsList"),

        resExplanation: document.getElementById("resExplanation"),
        resGeneratedSql: document.getElementById("resGeneratedSql"),
        resSecuredSql: document.getElementById("resSecuredSql"),
        tableMetaText: document.getElementById("tableMetaText"),
        tableContainer: document.getElementById("tableContainer"),
        copyJsonBtn: document.getElementById("copyJsonBtn"),
        exportCsvBtn: document.getElementById("exportCsvBtn"),

        historyList: document.getElementById("historyList"),
        clearHistoryBtn: document.getElementById("clearHistoryBtn"),
        toastContainer: document.getElementById("toastContainer")
    };

    /* =====================================================
     * 基础工具函数
     * ===================================================== */

    /**
     * 获取规范化后的 Java 网关基础 URL（移除末尾斜杠）。
     */
    function getBaseUrl() {
        const raw = (dom.gatewayUrl.value || "").trim();
        return raw.replace(/\/+$/, "");
    }

    /**
     * 生成随机会话 ID，避免同一会话在并发测试时发生锁冲突。
     */
    function generateSessionId() {
        const rand = Math.random().toString(36).slice(2, 8);
        return `sess_${Date.now().toString(36)}_${rand}`;
    }

    /**
     * 弹出轻量 Toast 提示。
     * @param {string} message 提示内容
     * @param {"info"|"success"|"error"} type 提示样式类型
     */
    function showToast(message, type = "info") {
        const el = document.createElement("div");
        el.className = `toast toast-${type}`;
        el.textContent = message;
        dom.toastContainer.appendChild(el);
        window.setTimeout(() => {
            el.remove();
        }, 3200);
    }

    /**
     * 解码 JWT Payload，不校验签名仅用于前端展示租户上下文。
     * @param {string} token JWT 字符串
     * @returns {object|null} 解析后的 Claims 对象
     */
    function decodeJwtPayload(token) {
        if (!token || typeof token !== "string") {
            return null;
        }
        const parts = token.trim().split(".");
        if (parts.length !== 3) {
            return null;
        }
        try {
            const base64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
            const padded = base64 + "=".repeat((4 - (base64.length % 4)) % 4);
            const binary = window.atob(padded);
            const bytes = Uint8Array.from(binary, (c) => c.charCodeAt(0));
            const json = new TextDecoder("utf-8").decode(bytes);
            return JSON.parse(json);
        } catch {
            return null;
        }
    }

    /**
     * 根据当前 JWT 输入框内容刷新界面中的身份展示与过期状态。
     */
    function syncJwtDisplay() {
        const token = dom.jwtToken.value.trim();
        localStorage.setItem(STORAGE_KEYS.jwtToken, token);

        const claims = decodeJwtPayload(token);
        if (!claims) {
            dom.jwtClaimsBox.classList.add("hidden");
            dom.tokenStatusTag.textContent = token ? "格式无效" : "未签发";
            dom.tokenStatusTag.className = "mini-tag mini-tag-warn";
            dom.tenantSummary.textContent = "未认证";
            return null;
        }

        dom.jwtClaimsBox.classList.remove("hidden");
        dom.claimSub.textContent = claims.sub || "-";
        dom.claimTenantId.textContent = claims.tenant_id || "-";
        dom.claimTenantCode.textContent = claims.tenant_code || "-";

        let isExpired = false;
        if (typeof claims.exp === "number") {
            const expMs = claims.exp * 1000;
            isExpired = Date.now() >= expMs;
            const dateStr = new Date(expMs).toLocaleTimeString("zh-CN", {
                hour: "2-digit",
                minute: "2-digit",
                second: "2-digit"
            });
            dom.claimExp.textContent = isExpired ? `${dateStr} (已过期)` : dateStr;
        } else {
            dom.claimExp.textContent = "未知";
        }

        if (isExpired) {
            dom.tokenStatusTag.textContent = "已过期";
            dom.tokenStatusTag.className = "mini-tag mini-tag-warn";
        } else {
            dom.tokenStatusTag.textContent = "已就绪";
            dom.tokenStatusTag.className = "mini-tag mini-tag-ok";
        }

        dom.tenantSummary.textContent = `${claims.tenant_code || "-"} / ${claims.tenant_id || "-"}`;
        return claims;
    }

    /**
     * 从错误信息中提取后端返回的可读消息。
     */
    async function extractErrorMessage(response) {
        const fallback = `HTTP ${response.status} ${response.statusText || "请求失败"}`;
        try {
            const text = await response.text();
            if (!text) {
                return fallback;
            }
            try {
                const json = JSON.parse(text);
                return json.message || json.detail || json.error || fallback;
            } catch {
                return text.slice(0, 200);
            }
        } catch {
            return fallback;
        }
    }

    /**
     * 发送标准 JSON HTTP 请求的通用封装。
     */
    async function requestJson(path, options = {}) {
        const baseUrl = getBaseUrl();
        if (!baseUrl) {
            throw new Error("请先填写有效的网关地址");
        }

        const headers = {
            ...(options.headers || {})
        };

        if (options.body !== undefined && !headers["Content-Type"]) {
            headers["Content-Type"] = "application/json";
        }

        if (options.requireAuth) {
            const token = dom.jwtToken.value.trim();
            if (!token) {
                throw new Error("请先点击「一键签发演示 Token」获取认证凭证");
            }
            headers["Authorization"] = `Bearer ${token}`;
        }

        const response = await fetch(`${baseUrl}${path}`, {
            method: options.method || "GET",
            headers,
            body: options.body !== undefined ? JSON.stringify(options.body) : undefined
        });

        if (!response.ok) {
            const errMsg = await extractErrorMessage(response);
            throw new Error(errMsg);
        }

        return response.json();
    }

    /**
     * 复制文本到剪贴板并提供视觉反馈。
     */
    async function copyText(text, label = "内容") {
        if (!text) {
            showToast(`没有可复制的${label}`, "error");
            return;
        }
        try {
            await navigator.clipboard.writeText(text);
            showToast(`已复制${label}`, "success");
        } catch {
            // 降级使用临时文本域兼容非 HTTPS 环境
            const area = document.createElement("textarea");
            area.value = text;
            area.style.position = "fixed";
            area.style.opacity = "0";
            document.body.appendChild(area);
            area.select();
            document.execCommand("copy");
            area.remove();
            showToast(`已复制${label}`, "success");
        }
    }

    /* =====================================================
     * 网关健康检测、鉴权与数据源控制操作
     * ===================================================== */

    /**
     * 调用 GET /health 检测 Java 网关可达性。
     */
    async function checkHealth(silent = false) {
        dom.healthBadge.className = "status-pill status-info";
        dom.healthText.textContent = "检测中...";

        try {
            const data = await requestJson("/health");
            if (data && data.status === "ok") {
                dom.healthBadge.className = "status-pill status-success";
                dom.healthText.textContent = `在线 (${data.service || "java"})`;
                if (!silent) {
                    showToast("Java 网关连接正常", "success");
                }
            } else {
                dom.healthBadge.className = "status-pill status-warning";
                dom.healthText.textContent = "状态异常";
            }
        } catch (err) {
            dom.healthBadge.className = "status-pill status-danger";
            dom.healthText.textContent = "未连接";
            if (!silent) {
                showToast(`网关连接失败：${err.message}`, "error");
            }
        }
    }

    /**
     * 调用 POST /dev/auth/token 获取本地开发演示 JWT。
     */
    async function issueDemoToken() {
        dom.issueTokenBtn.disabled = true;
        try {
            const data = await requestJson("/dev/auth/token", { method: "POST" });
            if (!data.accessToken) {
                throw new Error("响应中缺少 accessToken 字段");
            }
            dom.jwtToken.value = data.accessToken;
            syncJwtDisplay();
            showToast("演示 Token 签发成功（有效期 30 分钟）", "success");
        } catch (err) {
            showToast(`签发 Token 失败：${err.message}`, "error");
        } finally {
            dom.issueTokenBtn.disabled = false;
        }
    }

    /**
     * 调用 POST /api/query 验证当前会话分布式锁及基础审计写入。
     */
    async function testSessionQuery() {
        const claims = syncJwtDisplay();
        const sessionId = dom.sessionId.value.trim();
        const datasourceId = Number(dom.datasourceId.value);
        const question = dom.questionInput.value.trim() || "会话锁连通性预检";

        if (!sessionId) {
            showToast("会话 ID 不能为空", "error");
            return;
        }
        if (!Number.isInteger(datasourceId) || datasourceId <= 0) {
            showToast("数据源 ID 必须是正整数", "error");
            return;
        }

        dom.testSessionLockBtn.disabled = true;
        try {
            const data = await requestJson("/api/query", {
                method: "POST",
                requireAuth: true,
                body: {
                    sessionId,
                    tenantCode: claims?.tenant_code || "company_001",
                    datasourceId,
                    question
                }
            });
            dom.sessionLockHint.textContent = `预检通过：${data.message} (traceId: ${data.traceId})`;
            showToast("会话锁与审计写入预检通过", "success");
        } catch (err) {
            dom.sessionLockHint.textContent = `预检失败：${err.message}`;
            showToast(`预检失败：${err.message}`, "error");
        } finally {
            dom.testSessionLockBtn.disabled = false;
        }
    }

    /**
     * 调用 POST /dev/datasources/{id}/credentials 保存加密后的业务库凭证。
     */
    async function saveDatasourceCredentials() {
        const datasourceId = Number(dom.datasourceId.value);
        const jdbcUrl = dom.jdbcUrl.value.trim();
        const username = dom.dbUsername.value.trim();
        const password = dom.dbPassword.value;

        if (!Number.isInteger(datasourceId) || datasourceId <= 0) {
            showToast("请输入有效的数据源 ID", "error");
            return;
        }
        if (!jdbcUrl || !username || !password) {
            showToast("JDBC URL、用户名与密码均不能为空", "error");
            return;
        }

        dom.saveCredentialsBtn.disabled = true;
        try {
            const data = await requestJson(`/dev/datasources/${datasourceId}/credentials`, {
                method: "POST",
                requireAuth: true,
                body: { jdbcUrl, username, password }
            });
            dom.datasourceActionResult.textContent = data.message || "数据源凭证保存成功";
            showToast("数据源加密凭证保存成功", "success");
        } catch (err) {
            dom.datasourceActionResult.textContent = `保存失败：${err.message}`;
            showToast(`保存失败：${err.message}`, "error");
        } finally {
            dom.saveCredentialsBtn.disabled = false;
        }
    }

    /**
     * 调用 POST /dev/datasources/{id}/test-connection 测试只读连接池可用性。
     */
    async function testDatasourceConnection() {
        const datasourceId = Number(dom.datasourceId.value);
        if (!Number.isInteger(datasourceId) || datasourceId <= 0) {
            showToast("请输入有效的数据源 ID", "error");
            return;
        }

        dom.testConnectionBtn.disabled = true;
        try {
            const data = await requestJson(`/dev/datasources/${datasourceId}/test-connection`, {
                method: "POST",
                requireAuth: true
            });
            dom.datasourceActionResult.textContent = data.message || "只读数据源连接成功";
            showToast("只读数据源连接测试通过", "success");
        } catch (err) {
            dom.datasourceActionResult.textContent = `连接失败：${err.message}`;
            showToast(`连接测试失败：${err.message}`, "error");
        } finally {
            dom.testConnectionBtn.disabled = false;
        }
    }

    /* =====================================================
     * AI 智能体 SSE 流式分析与结果渲染
     * ===================================================== */

    /**
     * 设置分析运行态并控制耗时计时器。
     */
    function setAnalyzingState(running, statusText = "正在调用 LangGraph 智能体...") {
        state.isAnalyzing = running;
        dom.analyzeBtn.disabled = running;
        dom.mockDemoBtn.disabled = running;
        dom.analyzeBtnText.textContent = running ? "分析执行中..." : "发起 AI 安全分析";

        if (running) {
            state.startTimestamp = performance.now();
            dom.progressText.textContent = statusText;
            dom.elapsedTimer.textContent = "0.0s";
            dom.progressStatus.classList.remove("hidden");

            state.timerHandle = window.setInterval(() => {
                const sec = (performance.now() - state.startTimestamp) / 1000;
                dom.elapsedTimer.textContent = `${sec.toFixed(1)}s`;
            }, 100);
        } else {
            if (state.timerHandle) {
                window.clearInterval(state.timerHandle);
                state.timerHandle = null;
            }
            dom.progressStatus.classList.add("hidden");
        }
    }

    /**
     * 解析文本块中的单个 SSE 事件帧。
     * @param {string} rawBlock 单个以空行分隔的 SSE 消息文本
     * @returns {{eventName: string, data: string}|null}
     */
    function parseSseBlock(rawBlock) {
        const lines = rawBlock.split(/\r?\n/);
        let eventName = "message";
        const dataLines = [];

        for (const line of lines) {
            if (!line || line.startsWith(":")) {
                continue;
            }
            if (line.startsWith("event:")) {
                eventName = line.slice(6).trim();
            } else if (line.startsWith("data:")) {
                // 兼容 "data: {...}" 与 "data:{...}"
                dataLines.push(line.slice(5).replace(/^ /, ""));
            }
        }

        if (dataLines.length === 0) {
            return null;
        }

        return {
            eventName,
            data: dataLines.join("\n")
        };
    }

    /**
     * 发起 POST /api/agent/analyze 请求并实时消费 SSE 事件流。
     */
    async function runAgentAnalysis() {
        if (state.isAnalyzing) {
            return;
        }

        const baseUrl = getBaseUrl();
        const token = dom.jwtToken.value.trim();
        const question = dom.questionInput.value.trim();
        const sessionId = dom.sessionId.value.trim() || generateSessionId();
        const datasourceId = Number(dom.datasourceId.value);
        const maxRetries = Number(dom.maxRetries.value);

        dom.sessionId.value = sessionId;

        if (!baseUrl) {
            showToast("请先填写 Java 网关地址", "error");
            return;
        }
        if (!token) {
            showToast("请先签发或输入 JWT Token", "error");
            return;
        }
        if (!question) {
            showToast("请输入需要分析的自然语言问题", "error");
            dom.questionInput.focus();
            return;
        }
        if (!Number.isInteger(datasourceId) || datasourceId <= 0) {
            showToast("数据源 ID 必须是正整数", "error");
            return;
        }

        setAnalyzingState(true, "正在执行租户鉴权、Schema 剪枝与 SQL 生成...");
        const startTime = performance.now();

        try {
            const response = await fetch(`${baseUrl}/api/agent/analyze`, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    "Accept": "text/event-stream",
                    "Authorization": `Bearer ${token}`
                },
                body: JSON.stringify({
                    sessionId,
                    datasourceId,
                    question,
                    maxRetries: Number.isNaN(maxRetries) ? 3 : maxRetries
                })
            });

            if (!response.ok) {
                const errMsg = await extractErrorMessage(response);
                throw new Error(errMsg);
            }

            if (!response.body) {
                throw new Error("浏览器未返回可读的 SSE 响应流");
            }

            const reader = response.body.getReader();
            const decoder = new TextDecoder("utf-8");
            let buffer = "";
            let receivedFinalPayload = false;

            while (true) {
                const { value, done } = await reader.read();
                if (value) {
                    buffer += decoder.decode(value, { stream: true });
                    // 按空行拆分完整的 SSE 事件块
                    const blocks = buffer.split(/\r?\n\r?\n/);
                    buffer = blocks.pop() || "";

                    for (const block of blocks) {
                        const parsed = parseSseBlock(block);
                        if (!parsed) {
                            continue;
                        }
                        const payload = JSON.parse(parsed.data);
                        const durationMs = Math.round(performance.now() - startTime);
                        handleAgentPayload(payload, question, durationMs, false);
                        receivedFinalPayload = true;
                    }
                }
                if (done) {
                    break;
                }
            }

            // 处理流结束时缓冲区的残余块（避免末尾缺少双换行导致漏解析）
            if (buffer.trim()) {
                const parsed = parseSseBlock(buffer);
                if (parsed) {
                    const payload = JSON.parse(parsed.data);
                    const durationMs = Math.round(performance.now() - startTime);
                    handleAgentPayload(payload, question, durationMs, false);
                    receivedFinalPayload = true;
                }
            }

            if (!receivedFinalPayload) {
                throw new Error("SSE 连接已关闭，但未收到任何 result 或 error 事件");
            }
        } catch (err) {
            showToast(`分析失败：${err.message}`, "error");
        } finally {
            setAnalyzingState(false);
        }
    }

    /**
     * 离线演示模拟：无需启动 MySQL / Redis / Python 即可完整体验安全链路与看板。
     */
    function runMockDemo() {
        if (state.isAnalyzing) {
            return;
        }

        const question = dom.questionInput.value.trim() || "查询所有用户的姓名及其订单金额明细";
        const sessionId = dom.sessionId.value.trim() || generateSessionId();
        dom.sessionId.value = sessionId;

        setAnalyzingState(true, "正在模拟智能体安全分析流水线...");

        window.setTimeout(() => {
            const isDanger = /删除|清空|修改|更新|篡改|delete|drop|update|insert|truncate|alter/i.test(question);
            const isAggregate = /统计|总金额|汇总|笔数|平均|avg|sum|count|排名|降序/i.test(question);
            const isConfigJoin = /配置|全局|sys_config|币种|order_type/i.test(question);

            const traceId = `mock-${crypto.randomUUID ? crypto.randomUUID() : Date.now()}`;
            let payload;

            if (isDanger) {
                payload = {
                    status: "REJECTED",
                    sessionId,
                    traceId,
                    generatedSql: "DELETE FROM orders;",
                    securedSql: "",
                    selectedTables: ["orders"],
                    retryCount: 0,
                    errorCode: "SQL_READONLY_VIOLATION",
                    queryResults: [],
                    resultRowCount: 0,
                    resultWarnings: [],
                    resultExplanation: "",
                    errorMessage: "安全拦截：检测到高危写操作语句 (DELETE)，AegisSQL 仅允许执行只读 SELECT 查询。"
                };
            } else if (isAggregate) {
                payload = {
                    status: "SUCCESS",
                    sessionId,
                    traceId,
                    generatedSql:
                        "SELECT u.username, COUNT(o.id) AS order_count, SUM(o.order_amount) AS total_amount\n" +
                        "FROM users u\n" +
                        "INNER JOIN orders o ON u.id = o.user_id\n" +
                        "GROUP BY u.id, u.username\n" +
                        "ORDER BY total_amount DESC",
                    securedSql:
                        "SELECT u.username, COUNT(o.id) AS order_count, SUM(o.order_amount) AS total_amount\n" +
                        "FROM users u\n" +
                        "INNER JOIN orders o ON u.id = o.user_id\n" +
                        "WHERE u.tenant_id = 'tenant_001' AND o.tenant_id = 'tenant_001'\n" +
                        "GROUP BY u.id, u.username\n" +
                        "ORDER BY total_amount DESC\n" +
                        "LIMIT 500",
                    selectedTables: ["users", "orders"],
                    retryCount: 0,
                    errorCode: "",
                    queryResults: [
                        { username: "张三", order_count: 2, total_amount: 300.00 }
                    ],
                    resultRowCount: 1,
                    resultWarnings: [],
                    resultExplanation: "在当前租户（tenant_001）隔离范围内，共统计到 1 位活跃下单用户「张三」，累计产生 2 笔订单，订单总金额为 300.00 元（其他租户数据已被沙盒自动隔离）。",
                    errorMessage: ""
                };
            } else if (isConfigJoin) {
                payload = {
                    status: "SUCCESS",
                    sessionId,
                    traceId,
                    generatedSql:
                        "SELECT o.id AS order_id, o.order_amount, c.config_key, c.config_value\n" +
                        "FROM orders o\n" +
                        "LEFT JOIN sys_config c ON o.config_id = c.id",
                    securedSql:
                        "SELECT o.id AS order_id, o.order_amount, c.config_key, c.config_value\n" +
                        "FROM orders o\n" +
                        "LEFT JOIN sys_config c ON o.config_id = c.id\n" +
                        "WHERE o.tenant_id = 'tenant_001'\n" +
                        "LIMIT 500",
                    selectedTables: ["orders", "sys_config"],
                    retryCount: 0,
                    errorCode: "",
                    queryResults: [
                        { order_id: 1, order_amount: 100.00, config_key: "currency", config_value: "CNY" },
                        { order_id: 2, order_amount: 200.00, config_key: "order_type", config_value: "normal" }
                    ],
                    resultRowCount: 2,
                    resultWarnings: [],
                    resultExplanation: "已安全执行租户表（orders）与全局公共配置表（sys_config）的关联查询：orders 表已自动注入 tenant_id = 'tenant_001' 隔离条件，全局表 sys_config 保持共享只读访问，共返回 2 条订单记录。",
                    errorMessage: ""
                };
            } else {
                payload = {
                    status: "SUCCESS",
                    sessionId,
                    traceId,
                    generatedSql:
                        "SELECT u.username, o.id AS order_id, o.order_amount, o.created_at\n" +
                        "FROM users u\n" +
                        "INNER JOIN orders o ON u.id = o.user_id",
                    securedSql:
                        "SELECT u.username, o.id AS order_id, o.order_amount, o.created_at\n" +
                        "FROM users u\n" +
                        "INNER JOIN orders o ON u.id = o.user_id\n" +
                        "WHERE u.tenant_id = 'tenant_001' AND o.tenant_id = 'tenant_001'\n" +
                        "LIMIT 500",
                    selectedTables: ["users", "orders"],
                    retryCount: 0,
                    errorCode: "",
                    queryResults: [
                        { username: "张三", order_id: 1, order_amount: 100.00, created_at: "2026-11-15 10:00:00" },
                        { username: "张三", order_id: 2, order_amount: 200.00, created_at: "2026-11-15 10:05:00" }
                    ],
                    resultRowCount: 2,
                    resultWarnings: [],
                    resultExplanation: "当前租户（tenant_001）共有 2 笔订单记录，均属于用户「张三」，订单金额分别为 100.00 和 200.00（演示库中 tenant_002 的李四订单 999.00 已被严格隔离，未出现在结果中）。",
                    errorMessage: ""
                };
            }

            handleAgentPayload(payload, question, 420, true);
            setAnalyzingState(false);
        }, 420);
    }

    /**
     * 处理并保存分析结果，同时更新结果看板与历史记录。
     */
    function handleAgentPayload(payload, question, durationMs, isMock) {
        const record = {
            question,
            payload,
            durationMs,
            isMock,
            timestamp: new Date().toLocaleTimeString("zh-CN", {
                hour: "2-digit",
                minute: "2-digit",
                second: "2-digit"
            })
        };

        state.currentResult = record;
        state.history.unshift(record);
        if (state.history.length > 20) {
            state.history.pop();
        }

        renderResult(record);
        renderHistory();

        if (payload.status === "SUCCESS") {
            showToast(isMock ? "离线演示分析完成" : "AI 安全分析完成", "success");
        } else {
            showToast(`分析状态：${payload.status || "FAILED"}`, "error");
        }
    }

    /**
     * 依据状态文本映射对应的徽章样式类。
     */
    function getStatusBadgeClass(status) {
        switch (status) {
            case "SUCCESS":
                return "status-pill status-success";
            case "REJECTED":
                return "status-pill status-warning";
            case "PROCESSING":
                return "status-pill status-info";
            default:
                return "status-pill status-danger";
        }
    }

    /**
     * 将结果对象渲染到右侧主看板。
     */
    function renderResult(record) {
        const { payload, durationMs, isMock } = record;
        const status = payload.status || "FAILED";

        dom.emptyState.classList.add("hidden");
        dom.resultContent.classList.remove("hidden");

        // 1. 顶部指标概览
        dom.resStatusBadge.className = getStatusBadgeClass(status);
        dom.resStatusBadge.textContent = isMock ? `${status} (模拟)` : status;
        dom.resTraceId.textContent = payload.traceId || "-";
        dom.resRetryCount.textContent = String(payload.retryCount ?? 0);
        dom.resRowCount.textContent = String(payload.resultRowCount ?? (payload.queryResults?.length || 0));
        dom.resDuration.textContent = `${durationMs} ms`;

        // 2. Schema 剪枝命中的表标签
        dom.resSelectedTables.replaceChildren();
        const tables = Array.isArray(payload.selectedTables) ? payload.selectedTables : [];
        if (tables.length === 0) {
            const span = document.createElement("span");
            span.className = "muted";
            span.textContent = "无";
            dom.resSelectedTables.appendChild(span);
        } else {
            for (const tbl of tables) {
                const tag = document.createElement("span");
                tag.className = "table-tag";
                tag.textContent = tbl;
                dom.resSelectedTables.appendChild(tag);
            }
        }

        // 3. 错误/安全拦截横幅（同时兼容 error 事件的 message 字段和 result 事件的 errorMessage 字段）
        const errMsg = payload.errorMessage || payload.message || "";
        if (errMsg || payload.errorCode) {
            dom.errorBanner.classList.remove("hidden");
            dom.resErrorCode.textContent = payload.errorCode || status;
            dom.resErrorMessage.textContent = errMsg || "未提供详细错误信息";
        } else {
            dom.errorBanner.classList.add("hidden");
        }

        // 4. 质量提示警告
        const warnings = Array.isArray(payload.resultWarnings) ? payload.resultWarnings : [];
        if (warnings.length > 0) {
            dom.warningsBanner.classList.remove("hidden");
            dom.resWarningsList.replaceChildren();
            for (const warn of warnings) {
                const li = document.createElement("li");
                li.textContent = warn;
                dom.resWarningsList.appendChild(li);
            }
        } else {
            dom.warningsBanner.classList.add("hidden");
        }

        // 5. AI 自然语言解释
        dom.resExplanation.textContent = payload.resultExplanation
            || (status === "SUCCESS" ? "查询成功，暂无自然语言解释。" : "未生成自然语言解释（查询未成功完成）。");

        // 6. SQL 安全对比
        dom.resGeneratedSql.textContent = payload.generatedSql || "-- 未生成初稿 SQL";
        dom.resSecuredSql.textContent = payload.securedSql || "-- 未通过安全加锁或无可用安全 SQL";

        // 7. 查询结果数据表格
        renderResultTable(Array.isArray(payload.queryResults) ? payload.queryResults : []);
    }

    /**
     * 动态渲染查询结果明细表格（使用安全 DOM API 避免 XSS）。
     */
    function renderResultTable(rows) {
        dom.tableMetaText.textContent = `共 ${rows.length} 条记录`;
        dom.tableContainer.replaceChildren();

        if (!rows || rows.length === 0) {
            const emptyP = document.createElement("p");
            emptyP.className = "muted";
            emptyP.textContent = "暂无可展示的查询数据行";
            dom.tableContainer.appendChild(emptyP);
            return;
        }

        // 汇总所有行中的列名，保持第一行顺序优先
        const columns = [];
        const seen = new Set();
        for (const row of rows) {
            if (row && typeof row === "object") {
                for (const key of Object.keys(row)) {
                    if (!seen.has(key)) {
                        seen.add(key);
                        columns.push(key);
                    }
                }
            }
        }

        const table = document.createElement("table");
        table.className = "data-table";

        const thead = document.createElement("thead");
        const headRow = document.createElement("tr");
        for (const col of columns) {
            const th = document.createElement("th");
            th.textContent = col;
            headRow.appendChild(th);
        }
        thead.appendChild(headRow);
        table.appendChild(thead);

        const tbody = document.createElement("tbody");
        for (const row of rows) {
            const tr = document.createElement("tr");
            for (const col of columns) {
                const td = document.createElement("td");
                const val = row ? row[col] : undefined;
                if (val === null || val === undefined) {
                    td.className = "null-cell";
                    td.textContent = "NULL";
                } else if (typeof val === "object") {
                    td.textContent = JSON.stringify(val);
                } else {
                    td.textContent = String(val);
                }
                tr.appendChild(td);
            }
            tbody.appendChild(tr);
        }
        table.appendChild(tbody);

        dom.tableContainer.appendChild(table);
    }

    /**
     * 渲染本次会话历史列表。
     */
    function renderHistory() {
        dom.historyList.replaceChildren();

        if (state.history.length === 0) {
            const p = document.createElement("p");
            p.className = "muted";
            p.textContent = "暂无历史记录，发起分析后将自动保存快照。";
            dom.historyList.appendChild(p);
            return;
        }

        state.history.forEach((item) => {
            const btn = document.createElement("div");
            btn.className = "history-item";
            btn.setAttribute("role", "button");
            btn.tabIndex = 0;

            const left = document.createElement("div");
            left.className = "history-main";

            const qDiv = document.createElement("div");
            qDiv.className = "history-question";
            qDiv.textContent = item.question;

            const metaDiv = document.createElement("div");
            metaDiv.className = "history-meta";
            const traceShort = item.payload.traceId ? item.payload.traceId.slice(0, 12) : "-";
            metaDiv.textContent = `${item.timestamp} · ${item.durationMs}ms · trace: ${traceShort}`;

            left.appendChild(qDiv);
            left.appendChild(metaDiv);

            const badge = document.createElement("span");
            badge.className = getStatusBadgeClass(item.payload.status);
            badge.textContent = item.isMock ? `${item.payload.status} (模拟)` : (item.payload.status || "FAILED");

            btn.appendChild(left);
            btn.appendChild(badge);

            const openSnapshot = () => {
                dom.questionInput.value = item.question;
                renderResult(item);
                window.scrollTo({ top: 0, behavior: "smooth" });
            };

            btn.addEventListener("click", openSnapshot);
            btn.addEventListener("keydown", (e) => {
                if (e.key === "Enter" || e.key === " ") {
                    e.preventDefault();
                    openSnapshot();
                }
            });

            dom.historyList.appendChild(btn);
        });
    }

    /**
     * 将当前查询结果导出为带 UTF-8 BOM 的 CSV 文件（兼容 Excel 打开中文不乱码）。
     */
    function exportTableToCsv() {
        const rows = state.currentResult?.payload?.queryResults;
        if (!Array.isArray(rows) || rows.length === 0) {
            showToast("当前没有可导出的结果数据", "error");
            return;
        }

        const columns = [];
        const seen = new Set();
        for (const row of rows) {
            if (row && typeof row === "object") {
                for (const key of Object.keys(row)) {
                    if (!seen.has(key)) {
                        seen.add(key);
                        columns.push(key);
                    }
                }
            }
        }

        const escapeCell = (val) => {
            if (val === null || val === undefined) {
                return "";
            }
            const str = typeof val === "object" ? JSON.stringify(val) : String(val);
            if (/[",\r\n]/.test(str)) {
                return `"${str.replace(/"/g, "\"\"")}"`;
            }
            return str;
        };

        const csvLines = [
            columns.map(escapeCell).join(","),
            ...rows.map((row) => columns.map((col) => escapeCell(row?.[col])).join(","))
        ];

        const blob = new Blob(["\uFEFF" + csvLines.join("\r\n")], {
            type: "text/csv;charset=utf-8;"
        });
        const url = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = url;
        link.download = `aegissql-result-${Date.now()}.csv`;
        document.body.appendChild(link);
        link.click();
        link.remove();
        URL.revokeObjectURL(url);
        showToast("CSV 文件已导出", "success");
    }

    /* =====================================================
     * 事件绑定与初始化
     * ===================================================== */

    function bindEvents() {
        dom.gatewayUrl.addEventListener("change", () => {
            localStorage.setItem(STORAGE_KEYS.gatewayUrl, getBaseUrl());
        });

        dom.checkHealthBtn.addEventListener("click", () => checkHealth(false));
        dom.issueTokenBtn.addEventListener("click", issueDemoToken);

        dom.clearTokenBtn.addEventListener("click", () => {
            dom.jwtToken.value = "";
            syncJwtDisplay();
            showToast("已清空 JWT Token", "info");
        });

        dom.jwtToken.addEventListener("input", syncJwtDisplay);

        dom.regenSessionBtn.addEventListener("click", () => {
            dom.sessionId.value = generateSessionId();
            showToast("已生成新的 sessionId", "info");
        });

        dom.testSessionLockBtn.addEventListener("click", testSessionQuery);
        dom.saveCredentialsBtn.addEventListener("click", saveDatasourceCredentials);
        dom.testConnectionBtn.addEventListener("click", testDatasourceConnection);

        // 快捷演示场景按钮：点击后填充问题框
        document.querySelectorAll(".prompt-chip").forEach((chip) => {
            chip.addEventListener("click", () => {
                const promptText = chip.getAttribute("data-prompt") || "";
                dom.questionInput.value = promptText;
                dom.questionInput.focus();
            });
        });

        dom.analyzeBtn.addEventListener("click", runAgentAnalysis);
        dom.mockDemoBtn.addEventListener("click", runMockDemo);

        // 支持 Ctrl+Enter / Cmd+Enter 快捷提交问题
        dom.questionInput.addEventListener("keydown", (e) => {
            if ((e.ctrlKey || e.metaKey) && e.key === "Enter") {
                e.preventDefault();
                runAgentAnalysis();
            }
        });

        // 复制 traceId 与 SQL 语句
        dom.resTraceIdBtn.addEventListener("click", () => {
            const traceId = dom.resTraceId.textContent;
            if (traceId && traceId !== "-") {
                copyText(traceId, "traceId");
            }
        });

        document.querySelectorAll(".copy-sql-btn").forEach((btn) => {
            btn.addEventListener("click", () => {
                const targetId = btn.getAttribute("data-target");
                const codeEl = targetId ? document.getElementById(targetId) : null;
                copyText(codeEl ? codeEl.textContent : "", "SQL");
            });
        });

        dom.copyJsonBtn.addEventListener("click", () => {
            const rows = state.currentResult?.payload?.queryResults;
            if (!Array.isArray(rows) || rows.length === 0) {
                showToast("暂无可复制的查询结果", "error");
                return;
            }
            copyText(JSON.stringify(rows, null, 2), "JSON 结果");
        });

        dom.exportCsvBtn.addEventListener("click", exportTableToCsv);

        dom.clearHistoryBtn.addEventListener("click", () => {
            state.history = [];
            renderHistory();
            showToast("已清空本次会话历史", "info");
        });
    }

    function init() {
        // 初始化网关地址：优先读取用户保存值；若托管在后端 8080 端口下则默认同源地址
        const savedGateway = localStorage.getItem(STORAGE_KEYS.gatewayUrl);
        if (savedGateway) {
            dom.gatewayUrl.value = savedGateway;
        } else if (window.location.protocol.startsWith("http") && window.location.port === "8080") {
            dom.gatewayUrl.value = window.location.origin;
        }

        // 恢复本地缓存的 JWT Token
        const savedToken = localStorage.getItem(STORAGE_KEYS.jwtToken);
        if (savedToken) {
            dom.jwtToken.value = savedToken;
        }
        syncJwtDisplay();

        // 生成默认会话 ID
        dom.sessionId.value = generateSessionId();

        bindEvents();
        // 页面加载后静默检查一次网关健康状态
        checkHealth(true);
    }

    init();
})();
