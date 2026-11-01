package com.aegissql.service.impl;

import com.aegissql.entity.SchemaMetadata;
import com.aegissql.mapper.SchemaMetadataMapper;
import com.aegissql.service.SchemaMetadataService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SchemaMetadataServiceImpl implements SchemaMetadataService {

    private final SchemaMetadataMapper schemaMetadataMapper;


    @Override
    public SchemaMetadata findByDatasourceIdAndTableName(Long datasourceId, String tableName) {
        return schemaMetadataMapper.findByDatasourceIdAndTableName(datasourceId, tableName);
    }
}
