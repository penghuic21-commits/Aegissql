package com.aegissql.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * Java 网关发送给 Python 智能体的请求参数
 */
@Data
public class PythonAgentRequest {

    @NotBlank(message = "会话 ID 不能为空")
    @Size(max = 128, message = "会话 ID 长度不能超过 128")
    private String sessionId;

    private String traceId;

    private String tenantCode;

    private String tenantId;

    /**
     * 当前数据源的表访问类型：TENANT / GLOBAL
     */
    private Map<String, String> tableAccessTypes;

    @NotNull(message = "数据源 ID 不能为空")
    @Positive(message = "数据源 ID 必须大于 0")
    private Long datasourceId;

    @NotBlank(message = "查询问题不能为空")
    @Size(max = 2000, message = "查询问题长度不能超过 2000 个字符")
    private String question;

    /**
     * 最大自动纠错次数，默认 3 次
     */
    @Min(value = 0, message = "最大重试次数不能小于 0")
    @Max(value = 3, message = "最大重试次数不能大于 3")
    private Integer maxRetries = 3;

    private List<TableSchemaInfo> tableSchemas;
}