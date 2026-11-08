package com.aegissql.service.impl;

import com.aegissql.entity.DatasourceConfig;
import com.aegissql.mapper.DatasourceConfigMapper;
import com.aegissql.service.DatasourceConfigService;
import com.aegissql.service.DatasourceCredentialCryptoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DatasourceConfigServiceImpl implements DatasourceConfigService {

    private final DatasourceConfigMapper datasourceConfigMapper;

    private final DatasourceCredentialCryptoService cryptoService;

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

    @Override
    public DatasourceConfig findEnabledByIdAndTenantCode(
            Long datasourceId,
            String tenantCode) {

        if (datasourceId == null || datasourceId <= 0
                || tenantCode == null || tenantCode.isBlank()) {
            return null;
        }

        return datasourceConfigMapper.findEnabledByIdAndTenantCode(
                datasourceId,
                tenantCode
        );
    }

    @Override
    public boolean updateDatasourceCredentials(
            Long datasourceId,
            String tenantCode,
            String jdbcUrl,
            String username,
            String password) {

        if (datasourceId == null || datasourceId <= 0
                || tenantCode == null || tenantCode.isBlank()
                || jdbcUrl == null || jdbcUrl.isBlank()
                || username == null || username.isBlank()
                || password == null || password.isBlank()) {
            throw new IllegalArgumentException("数据源配置参数不完整");
        }

        if (!jdbcUrl.startsWith("jdbc:mysql://")) {
            throw new IllegalArgumentException("目前仅支持 MySQL 数据源");
        }

        // 加密数据库连接凭证
        String encryptedJdbcUrl = cryptoService.encrypt(jdbcUrl);
        String encryptedUsername = cryptoService.encrypt(username);
        String encryptedPassword = cryptoService.encrypt(password);

        // 保存加密后的凭证
        return datasourceConfigMapper.updateEncryptedCredentials(
                datasourceId,
                tenantCode,
                encryptedJdbcUrl,
                encryptedUsername,
                encryptedPassword
        ) > 0;
    }
}
