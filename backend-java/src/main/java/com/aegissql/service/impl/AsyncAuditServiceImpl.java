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
        try {
            int inserted = queryAuditLogService.insert(queryAuditLog);

            if (inserted == 0) {
                log.warn("审计记录初始化失败，traceId: {}", queryAuditLog.getTraceId());
            }
        } catch (Exception e) {
            log.error("异步写入审计日志失败，traceId: {}", queryAuditLog.getTraceId(), e);
        }
    }

    @Override
    @Async("auditExecutor")
    public void updateAuditLog(QueryAuditLog queryAuditLog) {
        try {
            int updated = queryAuditLogService.updateByTraceId(queryAuditLog);

            if (updated == 0) {
                log.warn("未找到对应审计记录，traceId: {}", queryAuditLog.getTraceId());
            }
        } catch (Exception e) {
            log.error("异步更新审计日志失败，traceId: {}", queryAuditLog.getTraceId(), e);
        }
    }
}
