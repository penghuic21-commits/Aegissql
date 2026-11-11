-- =====================================================
-- AegisSQL 数据库初始化脚本
-- 数据库：aegissql
-- 数据库类型：MySQL
-- =====================================================

CREATE DATABASE IF NOT EXISTS aegissql
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE aegissql;


-- =====================================================
-- 1. 多租户数据源配置表
-- 用途：管理数据源连接信息及沙盒阈值
-- =====================================================

CREATE TABLE IF NOT EXISTS aegis_datasource_config (
                                                       id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',

                                                       tenant_code VARCHAR(64) NOT NULL
                                                           COMMENT '所属租户编号',

                                                       datasource_key VARCHAR(100) NOT NULL
                                                           COMMENT '数据源路由标识',

                                                       encrypted_jdbc_url TEXT NOT NULL
                                                           COMMENT '加密后的只读连接地址',

                                                       encrypted_username TEXT NULL
                                                           COMMENT '加密后的数据库用户名',

                                                       encrypted_password TEXT NULL
                                                           COMMENT '加密后的数据库密码',

                                                       max_pool_size INT NOT NULL DEFAULT 10
                                                           COMMENT '最大连接池上限',

                                                       circuit_breaker_threshold INT NOT NULL DEFAULT 5
                                                           COMMENT '熔断触发阈值',

                                                       enabled TINYINT NOT NULL DEFAULT 1
                                                           COMMENT '启用状态：1启用，0禁用',

                                                       UNIQUE KEY uk_tenant_datasource (tenant_code, datasource_key)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci
    COMMENT='多租户数据源配置表';


-- =====================================================
-- 2. 表结构与词典元数据表
-- 用途：存储业务表结构、外键关系及词典字段信息
-- =====================================================

CREATE TABLE IF NOT EXISTS aegis_schema_metadata (
                                                     id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',

                                                     datasource_id BIGINT NOT NULL
                                                         COMMENT '数据源标识',

                                                     table_name VARCHAR(128) NOT NULL
                                                         COMMENT '数据库表名',

                                                     table_description VARCHAR(500)
                                                         COMMENT '表业务中文说明',

                                                     schema_description TEXT
                                                         COMMENT '建表结构描述',

                                                     has_tenant_id TINYINT NOT NULL DEFAULT 0
                                                         COMMENT '是否包含部门隔离字段：1是，0否',

                                                     access_type VARCHAR(16) NULL
                                                         COMMENT '表访问类型：TENANT-租户业务表，GLOBAL-全局公共表',

                                                     foreign_key_tables JSON
                                                         COMMENT '关联外键表清单',

                                                     dictionary_columns JSON
                                                         COMMENT '需建立相似词典的列名清单',

                                                     created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                                                         COMMENT '创建时间',

                                                     updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                                                         ON UPDATE CURRENT_TIMESTAMP
                                                         COMMENT '更新时间',

                                                     UNIQUE KEY uk_datasource_table (datasource_id, table_name)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci
    COMMENT='表结构与词典元数据表';


-- =====================================================
-- 3. 全链路安全与自愈审计表
-- 用途：记录提问、SQL 安检、自愈及执行全过程
-- =====================================================

CREATE TABLE IF NOT EXISTS aegis_query_audit_log (
                                                     id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',

                                                     trace_id VARCHAR(64) NOT NULL
                                                         COMMENT '全局追踪ID',

                                                     tenant_code VARCHAR(64) NOT NULL
                                                         COMMENT '租户编号',

                                                     user_account VARCHAR(128)
                                                         COMMENT '提问人账号',

                                                     original_question TEXT NOT NULL
                                                         COMMENT '用户原始问题',

                                                     selected_tables JSON
                                                         COMMENT '剪枝后选中的表名',

                                                     original_sql TEXT
                                                         COMMENT 'AI初稿SQL',

                                                     secured_sql TEXT
                                                         COMMENT '安检加锁后的SQL',

                                                     error_message TEXT
                                                         COMMENT '执行错误信息',

                                                     error_code VARCHAR(64)
                                                         COMMENT '执行错误编码',

                                                     retry_count INT NOT NULL DEFAULT 0
                                                         COMMENT '自愈重试次数',

                                                     correction_records JSON
                                                         COMMENT '词典纠错替换记录',

                                                     execution_time_ms BIGINT
                                                         COMMENT '沙盒执行耗时，单位毫秒',

                                                     result_row_count INT
                                                         COMMENT '查询结果行数',

                                                     result_warnings JSON
                                                         COMMENT '查询结果质量警告',

                                                     result_explanation TEXT
                                                         COMMENT 'AI查询结果解释',

                                                     final_status VARCHAR(32) NOT NULL
                                                         COMMENT '最终状态',

                                                     created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                                                         COMMENT '创建时间',

                                                     UNIQUE KEY uk_trace_id (trace_id),

                                                     KEY idx_tenant_created (tenant_code, created_at),

                                                     KEY idx_final_status (final_status)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci
    COMMENT='SQL查询审计日志表';