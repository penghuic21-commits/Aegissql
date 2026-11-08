package com.aegissql.service;

import javax.sql.DataSource;

public interface DatasourceConnectionManager {

    DataSource getReadOnlyDataSource(
            Long datasourceId,
            String tenantCode
    );

    boolean testConnection(Long datasourceId, String tenantCode);
}