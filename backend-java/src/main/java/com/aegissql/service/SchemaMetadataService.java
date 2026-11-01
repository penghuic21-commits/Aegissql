package com.aegissql.service;

import com.aegissql.entity.SchemaMetadata;

public interface SchemaMetadataService {

    SchemaMetadata findByDatasourceIdAndTableName(Long datasourceId, String tableName);
}
