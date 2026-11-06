-- =====================================================
-- AegisSQL 演示数据初始化脚本
-- 说明：
-- 1. 初始化演示租户和数据源配置
-- 2. 初始化业务表元数据
-- 3. 初始化演示业务数据库数据
-- =====================================================


-- =====================================================
-- 1. 初始化管控数据库
-- =====================================================

USE aegissql;

-- 1.1 登记演示租户的数据源
INSERT INTO aegis_datasource_config (
    tenant_code,
    datasource_key,
    encrypted_jdbc_url,
    max_pool_size,
    circuit_breaker_threshold,
    enabled
) VALUES (
             'company_001',
             'aegissql_demo',
             'DEMO_PLACEHOLDER_NOT_FOR_CONNECTION',
             10,
             5,
             1
         )
ON DUPLICATE KEY UPDATE
    enabled = 1;

-- 获取数据源 ID
SET @datasource_id = (
    SELECT id
    FROM aegis_datasource_config
    WHERE tenant_code = 'company_001'
      AND datasource_key = 'aegissql_demo'
    LIMIT 1
);


-- =====================================================
-- 2. 初始化表结构元数据
-- =====================================================

-- 2.1 用户表：租户业务表
INSERT INTO aegis_schema_metadata (
    datasource_id,
    table_name,
    table_description,
    schema_description,
    has_tenant_id,
    access_type,
    foreign_key_tables,
    dictionary_columns
) VALUES (
             @datasource_id,
             'users',
             '用户表',
             'users(id BIGINT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL, username VARCHAR(100) NOT NULL)',
             1,
             'TENANT',
             JSON_ARRAY(),
             JSON_ARRAY()
         )
ON DUPLICATE KEY UPDATE
                     table_description = '用户表',
                     has_tenant_id = 1,
                     access_type = 'TENANT';


-- 2.2 订单表：租户业务表
INSERT INTO aegis_schema_metadata (
    datasource_id,
    table_name,
    table_description,
    schema_description,
    has_tenant_id,
    access_type,
    foreign_key_tables,
    dictionary_columns
) VALUES (
             @datasource_id,
             'orders',
             '订单表',
             'orders(id BIGINT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL, user_id BIGINT NOT NULL, config_id BIGINT, order_amount DECIMAL(12,2), created_at DATETIME)',
             1,
             'TENANT',
             JSON_ARRAY('users', 'sys_config'),
             JSON_ARRAY()
         )
ON DUPLICATE KEY UPDATE
                     table_description = '订单表',
                     has_tenant_id = 1,
                     access_type = 'TENANT';


-- 2.3 系统配置表：全局公共表
INSERT INTO aegis_schema_metadata (
    datasource_id,
    table_name,
    table_description,
    schema_description,
    has_tenant_id,
    access_type,
    foreign_key_tables,
    dictionary_columns
) VALUES (
             @datasource_id,
             'sys_config',
             '系统公共配置表',
             'sys_config(id BIGINT PRIMARY KEY, config_key VARCHAR(100), config_value VARCHAR(255))',
             0,
             'GLOBAL',
             JSON_ARRAY(),
             JSON_ARRAY()
         )
ON DUPLICATE KEY UPDATE
                     table_description = '系统公共配置表',
                     has_tenant_id = 0,
                     access_type = 'GLOBAL';


-- =====================================================
-- 3. 初始化演示业务数据库
-- =====================================================

USE aegissql_demo;

-- 3.1 用户表数据
INSERT IGNORE INTO users (
    id,
    tenant_id,
    username
) VALUES
      (1, 'tenant_001', '张三'),
      (2, 'tenant_002', '李四');


-- 3.2 公共配置表数据
INSERT IGNORE INTO sys_config (
    id,
    config_key,
    config_value
) VALUES
      (1, 'currency', 'CNY'),
      (2, 'order_type', 'normal');


-- 3.3 订单表数据
INSERT IGNORE INTO orders (
    id,
    tenant_id,
    user_id,
    config_id,
    order_amount
) VALUES
      (1, 'tenant_001', 1, 1, 100.00),
      (2, 'tenant_001', 1, 2, 200.00),
      (3, 'tenant_002', 2, 1, 999.00);


-- =====================================================
-- 4. 初始化完成提示
-- =====================================================

SELECT 'AegisSQL demo data initialized successfully' AS message;