package com.aegissql.dto;

import lombok.Data;

/**
 * Java 网关发送给 Python 智能体的请求参数
 */
@Data
public class PythonAgentRequest {

    private String sessionId;

    private String tenantCode;

    private Long datasourceId;

    private String question;

    /**
     * 最大自动纠错次数，默认 3 次
     */
    private Integer maxRetries = 3;
}