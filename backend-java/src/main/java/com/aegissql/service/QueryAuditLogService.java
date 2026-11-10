package com.aegissql.service;

import com.aegissql.entity.QueryAuditLog;

public interface QueryAuditLogService {

    QueryAuditLog findByTraceId(String traceId);

    int insert(QueryAuditLog queryAuditLog);

    int updateByTraceId(QueryAuditLog queryAuditLog);
}