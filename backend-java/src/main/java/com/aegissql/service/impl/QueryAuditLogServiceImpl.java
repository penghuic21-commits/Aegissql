package com.aegissql.service.impl;

import com.aegissql.entity.QueryAuditLog;
import com.aegissql.mapper.QueryAuditLogMapper;
import com.aegissql.service.QueryAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class QueryAuditLogServiceImpl implements QueryAuditLogService {

    private final QueryAuditLogMapper queryAuditLogMapper;

    @Override
    public QueryAuditLog findByTraceId(String traceId) {
        return queryAuditLogMapper.findByTraceId(traceId);
    }

    @Override
    public int insert(QueryAuditLog queryAuditLog) {
        return queryAuditLogMapper.insert(queryAuditLog);
    }

    @Override
    public int updateByTraceId(QueryAuditLog queryAuditLog) {
        return queryAuditLogMapper.updateByTraceId(queryAuditLog);
    }
}