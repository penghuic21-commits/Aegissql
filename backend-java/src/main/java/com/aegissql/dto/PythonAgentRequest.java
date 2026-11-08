package com.aegissql.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * Java 网关发送给 Python 智能体的请求参数
 */
@Data
public class PythonAgentRequest {

    private String sessionId;

    private String traceId;

    private String tenantCode;

    private String tenantId;

    /**
     * 当前数据源的表访问类型：TENANT / GLOBAL
     */
    private Map<String, String> tableAccessTypes;

    private Long datasourceId;

    private String question;

    /**
     * 最大自动纠错次数，默认 3 次
     */
    private Integer maxRetries = 3;

    private List<TableSchemaInfo> tableSchemas;
}