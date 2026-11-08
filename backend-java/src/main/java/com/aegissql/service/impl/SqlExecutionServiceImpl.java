package com.aegissql.service.impl;

import com.aegissql.dto.SqlExecutionRequest;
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
                            row.put(columnName, resultSet.getObject(i));
                        }

                        rows.add(row);
                    }

                    return rows;
                }
            }

        } catch (SQLException e) {
            throw new IllegalStateException("只读 SQL 查询执行失败", e);
        }
    }
}