package com.aegissql.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class SchemaMetadata {

    private Long id;

    private Long datasourceId;

    private String tableName;

    private String tableDescription;

    private String schemaDescription;

    private Integer hasTenantId;

    /**
     * 表访问类型：TENANT-租户业务表，GLOBAL-全局公共表
     */
    private String accessType;

    private String foreignKeyTables;

    private String dictionaryColumns;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}