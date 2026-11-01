package com.aegissql.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class QueryRequest {

    /**
     * 会话 ID
     */
    @NotBlank(message = "会话 ID 不能为空")
    private String sessionId;

    /**
     * 租户编号
     */
    @NotBlank(message = "租户编号不能为空")
    private String tenantCode;

    /**
     * 数据源 ID
     */
    @NotNull(message = "数据源 ID 不能为空")
    private Long datasourceId;

    /**
     * 用户自然语言问题
     */
    @NotBlank(message = "查询问题不能为空")
    private String question;
}