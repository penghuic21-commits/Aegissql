package com.aegissql.mapper;

import com.aegissql.entity.DatasourceConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface DatasourceConfigMapper {

    @Select("""
            SELECT id, tenant_code, datasource_key, encrypted_jdbc_url,
                   encrypted_username, encrypted_password,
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

    @Select("""
    SELECT id, tenant_code, datasource_key, encrypted_jdbc_url,
           encrypted_username, encrypted_password,
           max_pool_size, circuit_breaker_threshold, enabled
    FROM aegis_datasource_config
    WHERE id = #{datasourceId}
      AND tenant_code = #{tenantCode}
      AND enabled = 1
""")
    DatasourceConfig findEnabledByIdAndTenantCode(
            @Param("datasourceId") Long datasourceId,
            @Param("tenantCode") String tenantCode
    );

    @Update("""
    UPDATE aegis_datasource_config
    SET encrypted_jdbc_url = #{encryptedJdbcUrl},
        encrypted_username = #{encryptedUsername},
        encrypted_password = #{encryptedPassword}
    WHERE id = #{datasourceId}
      AND tenant_code = #{tenantCode}
""")
    int updateEncryptedCredentials(
            @Param("datasourceId") Long datasourceId,
            @Param("tenantCode") String tenantCode,
            @Param("encryptedJdbcUrl") String encryptedJdbcUrl,
            @Param("encryptedUsername") String encryptedUsername,
            @Param("encryptedPassword") String encryptedPassword
    );
}
