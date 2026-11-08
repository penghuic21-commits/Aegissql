package com.aegissql.service;

import com.aegissql.entity.DatasourceConfig;

public interface DatasourceConfigService {

    DatasourceConfig findByTenantAndKey(String tenantCode, String datasourceKey);

    boolean isDatasourceAvailable(Long datasourceId, String tenantCode);

    DatasourceConfig findEnabledByIdAndTenantCode(Long datasourceId, String tenantCode);

    boolean updateDatasourceCredentials(
            Long datasourceId,
            String tenantCode,
            String jdbcUrl,
            String username,
            String password
    );
}
