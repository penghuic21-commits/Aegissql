package com.aegissql.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class QueryAuditLog {

    private Long id;

    private String traceId;

    private String tenantCode;

    private String userAccount;

    private String originalQuestion;

    private String selectedTables;

    private String originalSql;

    private String securedSql;

    private String errorMessage;

    /**
     * 执行错误编码
     */
    private String errorCode;

    private Integer retryCount;

    private String correctionRecords;

    private Long executionTimeMs;

    private String finalStatus;

    private LocalDateTime createdAt;
}