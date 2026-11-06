package com.aegissql.service;

import com.aegissql.entity.SchemaMetadata;

import java.util.List;

public interface SchemaMetadataService {

    SchemaMetadata findByDatasourceIdAndTableName(Long datasourceId, String tableName);

    List<SchemaMetadata> findAllByDatasourceId(Long datasourceId);
}
