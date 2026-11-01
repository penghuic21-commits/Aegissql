package com.aegissql.service.impl;


import com.aegissql.entity.QueryAuditLog;
import com.aegissql.service.AsyncAuditService;
import com.aegissql.service.QueryAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class AsyncAuditServiceImpl implements AsyncAuditService {

    private final QueryAuditLogService queryAuditLogService;


    @Override
    @Async("auditExecutor")
    public void saveAuditLog(QueryAuditLog queryAuditLog) {
        try{
            queryAuditLogService.insert(queryAuditLog);
        } catch (Exception e) {
            log.error("异步保存审计日志失败，traceId: {}", queryAuditLog.getTraceId(), e);
        }
    }
}
