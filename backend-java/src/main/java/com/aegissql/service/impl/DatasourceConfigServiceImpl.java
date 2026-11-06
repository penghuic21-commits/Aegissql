package com.aegissql.service.impl;

import com.aegissql.entity.DatasourceConfig;
import com.aegissql.mapper.DatasourceConfigMapper;
import com.aegissql.service.DatasourceConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DatasourceConfigServiceImpl implements DatasourceConfigService {

    private final DatasourceConfigMapper datasourceConfigMapper;

    @Override
    public DatasourceConfig findByTenantAndKey(
            String tenantCode,
            String datasourceKey) {
        return datasourceConfigMapper.findByTenantAndKey(
                tenantCode, datasourceKey);
    }

    @Override
    public boolean isDatasourceAvailable(
            Long datasourceId,
            String tenantCode) {

        if (datasourceId == null || datasourceId <= 0
                || tenantCode == null || tenantCode.isBlank()) {
            return false;
        }

        return datasourceConfigMapper
                .countEnabledByIdAndTenantCode(datasourceId, tenantCode) > 0;
    }
}
