package com.aegissql.service.impl;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import javax.sql.DataSource;

import com.aegissql.entity.DatasourceConfig;
import com.aegissql.service.DatasourceConfigService;
import com.aegissql.service.DatasourceConnectionManager;
import com.aegissql.service.DatasourceCredentialCryptoService;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DatasourceConnectionManagerImpl
        implements DatasourceConnectionManager, DisposableBean {

    private final DatasourceConfigService datasourceConfigService;

    private final DatasourceCredentialCryptoService cryptoService;

    private final ConcurrentMap<Long, PoolEntry> pools =
            new ConcurrentHashMap<>();

    @Override
    public DataSource getReadOnlyDataSource(
            Long datasourceId,
            String tenantCode) {

        if (datasourceId == null || datasourceId <= 0
                || tenantCode == null || tenantCode.isBlank()) {
            throw new IllegalArgumentException("数据源参数不合法");
        }

        // 必须先验证数据源归属，再获取连接池
        DatasourceConfig config =
                datasourceConfigService.findEnabledByIdAndTenantCode(
                        datasourceId,
                        tenantCode
                );

        if (config == null) {
            throw new IllegalStateException(
                    "数据源不存在、未启用或无权访问"
            );
        }

        PoolFingerprint fingerprint = new PoolFingerprint(
                config.getTenantCode(),
                config.getDatasourceKey(),
                config.getEncryptedJdbcUrl(),
                config.getEncryptedUsername(),
                config.getEncryptedPassword(),
                config.getMaxPoolSize()
        );

        // 同一数据源复用连接池，配置变化时重新创建
        PoolEntry entry = pools.compute(datasourceId, (id, current) -> {

            if (current != null
                    && current.fingerprint().equals(fingerprint)
                    && !current.dataSource().isClosed()) {
                return current;
            }

            if (current != null) {
                current.dataSource().close();
            }

            return new PoolEntry(
                    fingerprint,
                    createReadOnlyPool(config)
            );
        });

        return entry.dataSource();
    }

    private HikariDataSource createReadOnlyPool(
            DatasourceConfig config) {

        if (isBlank(config.getEncryptedJdbcUrl())
                || isBlank(config.getEncryptedUsername())
                || isBlank(config.getEncryptedPassword())) {
            throw new IllegalStateException("数据源加密凭证不完整");
        }

        // 解密数据库连接凭证
        String jdbcUrl = cryptoService.decrypt(
                config.getEncryptedJdbcUrl()
        );

        String username = cryptoService.decrypt(
                config.getEncryptedUsername()
        );

        String password = cryptoService.decrypt(
                config.getEncryptedPassword()
        );

        // 当前项目只允许连接 MySQL
        if (!jdbcUrl.startsWith("jdbc:mysql://")) {
            throw new IllegalArgumentException("不支持的数据源类型");
        }

        Integer maxPoolSize = config.getMaxPoolSize();

        if (maxPoolSize == null
                || maxPoolSize < 1
                || maxPoolSize > 50) {
            throw new IllegalArgumentException("连接池大小配置不合法");
        }

        HikariConfig hikariConfig = new HikariConfig();

        hikariConfig.setPoolName(
                "aegissql-readonly-" + config.getId()
        );

        hikariConfig.setJdbcUrl(jdbcUrl);
        hikariConfig.setUsername(username);
        hikariConfig.setPassword(password);

        hikariConfig.setMaximumPoolSize(maxPoolSize);
        hikariConfig.setMinimumIdle(1);

        // 连接级只读标记
        hikariConfig.setReadOnly(true);

        // 获取连接的等待超时
        hikariConfig.setConnectionTimeout(3000);
        hikariConfig.setValidationTimeout(1000);

        return new HikariDataSource(hikariConfig);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @Override
    public void destroy() {
        pools.values().forEach(
                entry -> entry.dataSource().close()
        );

        pools.clear();
    }

    private record PoolEntry(
            PoolFingerprint fingerprint,
            HikariDataSource dataSource
    ) {}

    private record PoolFingerprint(
            String tenantCode,
            String datasourceKey,
            String jdbcUrl,
            String username,
            String password,
            Integer maxPoolSize
    ) {}

    @Override
    public boolean testConnection(Long datasourceId, String tenantCode) {

        DataSource dataSource = getReadOnlyDataSource(
                datasourceId,
                tenantCode
        );

        try (
                var connection = dataSource.getConnection();
                var statement = connection.createStatement();
                var resultSet = statement.executeQuery("SELECT 1")
        ) {
            return resultSet.next() && resultSet.getInt(1) == 1;

        } catch (java.sql.SQLException e) {
            throw new IllegalStateException("只读数据源连接测试失败", e);
        }
    }
}