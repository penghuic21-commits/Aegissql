package com.aegissql.mapper;

import com.aegissql.entity.SchemaMetadata;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SchemaMetadataMapper {

    @Select("""
        SELECT id, datasource_id, table_name, table_description,
               schema_description, has_tenant_id, access_type, foreign_key_tables,
               dictionary_columns, created_at, updated_at
        FROM aegis_schema_metadata
        WHERE datasource_id = #{datasourceId}
          AND table_name = #{tableName}
    """)
    SchemaMetadata findByDatasourceIdAndTableName(
            @Param("datasourceId") Long datasourceId,
            @Param("tableName") String tableName
    );

    @Select("""
        SELECT id, datasource_id, table_name, table_description,
               schema_description, has_tenant_id, access_type,
               foreign_key_tables, dictionary_columns,
               created_at, updated_at
        FROM aegis_schema_metadata
        WHERE datasource_id = #{datasourceId}
    """)
    List<SchemaMetadata> findAllByDatasourceId(
            @Param("datasourceId") Long datasourceId
    );
}
