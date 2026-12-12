package com.aegissql.controller;

import com.aegissql.dto.PythonAgentRequest;
import com.aegissql.dto.TableSchemaInfo;
import com.aegissql.entity.QueryAuditLog;
import com.aegissql.entity.SchemaMetadata;
import com.aegissql.service.AsyncAuditService;
import com.aegissql.service.DatasourceConfigService;
import com.aegissql.service.PythonAgentService;
import com.aegissql.service.SchemaMetadataService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;
import java.util.*;


@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class PythonAgentController {

    private final PythonAgentService pythonAgentService;

    private final DatasourceConfigService datasourceConfigService;

    private final SchemaMetadataService schemaMetadataService;

    private final AsyncAuditService asyncAuditService;

    private final ObjectMapper objectMapper;

    @PostMapping(value = "/analyze", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> analyze(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PythonAgentRequest request) {

        // 1. 从 JWT 获取可信租户身份
        String tenantId = jwt.getClaimAsString("tenant_id");
        String tenantCode = jwt.getClaimAsString("tenant_code");

        if (tenantId == null || tenantId.isBlank()
                || tenantCode == null || tenantCode.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "JWT 缺少有效的租户身份"
            );
        }

        // 2. 验证数据源归属及启用状态
        boolean available = datasourceConfigService.isDatasourceAvailable(
                request.getDatasourceId(),
                tenantCode
        );

        if (!available) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "当前租户无权访问该数据源或数据源未启用"
            );
        }

        // 3. 查询当前数据源的全部表元数据
        List<SchemaMetadata> metadataList =
                schemaMetadataService.findAllByDatasourceId(
                        request.getDatasourceId()
                );

        if (metadataList == null || metadataList.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "当前数据源尚未配置表结构元数据"
            );
        }

        // 4. 构建表名与访问类型映射
        Map<String, String> tableAccessTypes = new LinkedHashMap<>();

        for (SchemaMetadata metadata : metadataList) {

            String tableName = metadata.getTableName();
            String accessType = metadata.getAccessType();

            if (tableName == null || tableName.isBlank()
                    || accessType == null || accessType.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "表访问类型元数据配置不完整"
                );
            }

            tableName = tableName.trim();
            accessType = accessType.trim().toUpperCase(Locale.ROOT);

            // 校验表访问类型与实际字段配置是否一致
            Integer hasTenantId = metadata.getHasTenantId();

            boolean valid = switch (accessType) {
                case "TENANT" -> Integer.valueOf(1).equals(hasTenantId);
                case "GLOBAL" -> Integer.valueOf(0).equals(hasTenantId);
                default -> false;
            };

            if (!valid) {
                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "表访问类型与租户字段配置不一致"
                );
            }

            String key = tableName.toLowerCase(Locale.ROOT);

            if (tableAccessTypes.containsKey(key)) {
                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "存在重复的表结构元数据"
                );
            }

            tableAccessTypes.put(key, accessType);
        }

        // 构建完整表结构列表
        List<TableSchemaInfo> tableSchemas = new ArrayList<>();

        for (SchemaMetadata metadata : metadataList) {
            TableSchemaInfo schema = new TableSchemaInfo();

            schema.setTableName(metadata.getTableName());
            schema.setTableDescription(metadata.getTableDescription());
            schema.setSchemaDescription(metadata.getSchemaDescription());
            schema.setForeignKeyTables(metadata.getForeignKeyTables());
            schema.setDictionaryColumns(metadata.getDictionaryColumns());

            tableSchemas.add(schema);
        }

        // 5. 覆盖客户端传入的租户身份及表访问类型
        request.setTraceId(UUID.randomUUID().toString());
        request.setTenantId(tenantId);
        request.setTenantCode(tenantCode);
        request.setTableAccessTypes(tableAccessTypes);
        request.setTableSchemas(tableSchemas);

        // 6. 创建初始审计记录
        QueryAuditLog auditLog = new QueryAuditLog();
        auditLog.setTraceId(request.getTraceId());
        auditLog.setTenantCode(tenantCode);
        auditLog.setUserAccount(jwt.getSubject());
        auditLog.setOriginalQuestion(request.getQuestion());
        auditLog.setRetryCount(0);
        auditLog.setFinalStatus("PROCESSING");
        auditLog.setCreatedAt(LocalDateTime.now());

        asyncAuditService.saveAuditLog(auditLog);

        long startTime = System.nanoTime();

        return pythonAgentService.analyze(request)
                .publishOn(Schedulers.boundedElastic())
                .doOnNext(event -> {
                    if (!"result".equals(event.event())
                            && !"error".equals(event.event())) {
                        return;
                    }

                    QueryAuditLog updateLog = buildAuditLog(
                            event.data(),
                            request.getTraceId(),
                            startTime
                    );

                    asyncAuditService.updateAuditLog(updateLog);
                })
                .doOnError(error -> {
                    QueryAuditLog updateLog = new QueryAuditLog();

                    updateLog.setTraceId(request.getTraceId());

                    updateLog.setExecutionTimeMs(
                            (System.nanoTime() - startTime) / 1_000_000
                    );

                    updateLog.setFinalStatus("EXECUTION_FAILED");

                    String errorMessage = error.getMessage();

                    updateLog.setErrorMessage(
                            errorMessage == null || errorMessage.isBlank()
                                    ? error.getClass().getSimpleName()
                                    : errorMessage
                    );

                    asyncAuditService.updateAuditLog(updateLog);
                });
    }

    private QueryAuditLog buildAuditLog(
            String data,
            String traceId,
            long startTime
    ) {
        QueryAuditLog auditLog = new QueryAuditLog();

        auditLog.setTraceId(traceId);
        auditLog.setRetryCount(0);
        auditLog.setExecutionTimeMs(
                (System.nanoTime() - startTime) / 1_000_000
        );

        try {
            JsonNode payload = objectMapper.readTree(data);

            auditLog.setOriginalSql(
                    getJsonText(payload, "generatedSql")
            );
            auditLog.setSecuredSql(
                    getJsonText(payload, "securedSql")
            );
            auditLog.setRetryCount(
                    payload.path("retryCount").asInt(0)
            );

            String errorMessage = getJsonText(payload, "errorMessage");

            // 兼容 Python error 事件中的 message 字段
            if (errorMessage == null || errorMessage.isBlank()) {
                errorMessage = getJsonText(payload, "message");
            }

            auditLog.setErrorMessage(errorMessage);

            auditLog.setErrorCode(
                    getJsonText(payload, "errorCode")
            );

            String status = getJsonText(payload, "status");
            auditLog.setFinalStatus(
                    status == null ? "FAILED" : status
            );

            JsonNode selectedTables = payload.get("selectedTables");

            auditLog.setSelectedTables(
                    selectedTables == null || selectedTables.isNull()
                            ? "[]"
                            : selectedTables.toString()
            );

            JsonNode resultRowCount = payload.get("resultRowCount");

            if (resultRowCount != null && !resultRowCount.isNull()) {
                auditLog.setResultRowCount(resultRowCount.asInt());
            }

            JsonNode resultWarnings = payload.get("resultWarnings");

            if (resultWarnings != null && !resultWarnings.isNull()) {
                auditLog.setResultWarnings(resultWarnings.toString());
            }

            auditLog.setResultExplanation(
                    getJsonText(payload, "resultExplanation")
            );

        } catch (JsonProcessingException e) {
            auditLog.setFinalStatus("FAILED");
        }

        return auditLog;
    }

    private String getJsonText(JsonNode payload, String field) {
        JsonNode value = payload.get(field);

        return value == null || value.isNull()
                ? null
                : value.asText();
    }
}
