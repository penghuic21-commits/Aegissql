package com.aegissql.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class SqlExecutionRequest {

    @NotBlank(message = "追踪 ID 不能为空")
    private String traceId;

    @NotNull
    @Positive
    private Long datasourceId;

    @NotBlank(message = "租户 ID 不能为空")
    private String tenantId;

    @NotBlank(message = "租户编码不能为空")
    private String tenantCode;

    @NotBlank(message = "安全 SQL 不能为空")
    private String securedSql;
}