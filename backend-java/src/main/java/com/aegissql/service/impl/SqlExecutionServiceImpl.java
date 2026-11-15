package com.aegissql.service.impl;

import com.aegissql.dto.SqlExecutionRequest;
import com.aegissql.exception.SqlExecutionException;
import com.aegissql.service.DatasourceConnectionManager;
import com.aegissql.service.SqlExecutionService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SqlExecutionServiceImpl implements SqlExecutionService {

    private final DatasourceConnectionManager datasourceConnectionManager;

    @Override
    public List<Map<String, Object>> executeQuery(SqlExecutionRequest request) {

        if (request == null
                || request.getDatasourceId() == null
                || request.getTenantCode() == null
                || request.getTenantCode().isBlank()
                || request.getTenantId() == null
                || request.getTenantId().isBlank()
                || request.getSecuredSql() == null
                || request.getSecuredSql().isBlank()) {
            throw new IllegalArgumentException("SQL 执行参数不完整");
        }

        // 获取当前租户对应的只读数据源
        var dataSource = datasourceConnectionManager.getReadOnlyDataSource(
                request.getDatasourceId(),
                request.getTenantCode()
        );

        try (Connection connection = dataSource.getConnection()) {

            // 开启连接级只读标记
            connection.setReadOnly(true);

            try (Statement statement = connection.createStatement()) {

                // 最多执行 3 秒
                statement.setQueryTimeout(3);

                // 最多返回 500 行
                statement.setMaxRows(500);

                try (ResultSet resultSet = statement.executeQuery(
                        request.getSecuredSql())) {

                    ResultSetMetaData metaData = resultSet.getMetaData();
                    int columnCount = metaData.getColumnCount();

                    List<Map<String, Object>> rows = new ArrayList<>();

                    while (resultSet.next()) {

                        Map<String, Object> row = new LinkedHashMap<>();

                        for (int i = 1; i <= columnCount; i++) {
                            String columnName = metaData.getColumnLabel(i);

                            if (columnName == null || columnName.isBlank()) {
                                columnName = "column_" + i;
                            }

                            String uniqueColumnName = columnName;
                            int suffix = 2;

                            while (row.containsKey(uniqueColumnName)) {
                                uniqueColumnName = columnName + "_" + suffix++;
                            }

                            row.put(uniqueColumnName, resultSet.getObject(i));
                        }

                        rows.add(row);
                    }

                    return rows;
                }
            }

        } catch (SQLException e) {
            boolean retryable = isRetryableSqlError(e);

            throw new SqlExecutionException(
                    "MYSQL_" + e.getErrorCode(),
                    retryable
                            ? "SQL 执行失败：" + e.getMessage()
                            : "数据库执行失败，错误码：" + e.getErrorCode(),
                    retryable,
                    e
            );
        }
    }

    private boolean isRetryableSqlError(SQLException exception) {

        for (
                SQLException current = exception;
                current != null;
                current = current.getNextException()
        ) {
            switch (current.getErrorCode()) {
                case 1052: // 字段名不明确
                case 1054: // 未知字段
                case 1055: // GROUP BY 字段错误
                case 1064: // SQL 语法错误
                case 1066: // 表别名重复
                case 1111: // 聚合函数使用错误
                case 1146: // 表不存在
                case 1305: // 函数不存在
                    return true;
                default:
                    break;
            }
        }

        return false;
    }
}