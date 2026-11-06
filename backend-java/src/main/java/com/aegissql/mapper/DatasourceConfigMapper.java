package com.aegissql.mapper;

import com.aegissql.entity.DatasourceConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DatasourceConfigMapper {

    @Select("""
        SELECT id, tenant_code, datasource_key, encrypted_jdbc_url,
               max_pool_size, circuit_breaker_threshold, enabled
        FROM aegis_datasource_config
        WHERE tenant_code = #{tenantCode}
        AND datasource_key = #{datasourceKey}
        """)
    DatasourceConfig findByTenantAndKey(
            @Param("tenantCode") String tenantCode,
            @Param("datasourceKey") String datasourceKey
    );

    @Select("""
    SELECT COUNT(1)
    FROM aegis_datasource_config
    WHERE id = #{datasourceId}
      AND tenant_code = #{tenantCode}
      AND enabled = 1
""")
    int countEnabledByIdAndTenantCode(
            @Param("datasourceId") Long datasourceId,
            @Param("tenantCode") String tenantCode
    );
}
