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

    private String foreignKeyTables;

    private String dictionaryColumns;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}