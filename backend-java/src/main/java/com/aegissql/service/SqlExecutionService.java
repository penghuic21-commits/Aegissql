package com.aegissql.service;

import com.aegissql.dto.SqlExecutionRequest;

import java.util.List;
import java.util.Map;

public interface SqlExecutionService {

    /**
     * 执行经过安全校验的只读 SQL
     */
    List<Map<String, Object>> executeQuery(SqlExecutionRequest request);
}