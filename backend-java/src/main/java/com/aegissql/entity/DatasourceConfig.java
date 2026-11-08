package com.aegissql.entity;

import lombok.Data;

@Data
public class DatasourceConfig {

    private Long id;
    private String tenantCode;
    private String datasourceKey;
    private String encryptedJdbcUrl;
    private String encryptedUsername;
    private String encryptedPassword;
    private Integer maxPoolSize;
    private Integer circuitBreakerThreshold;
    private Integer enabled;
}
