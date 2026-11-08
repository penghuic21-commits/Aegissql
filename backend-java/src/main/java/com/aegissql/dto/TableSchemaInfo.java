package com.aegissql.dto;

import lombok.Data;

@Data
public class TableSchemaInfo {

    private String tableName;

    private String tableDescription;

    private String schemaDescription;

    private String foreignKeyTables;

    private String dictionaryColumns;
}