package com.aegissql.service;

import com.aegissql.entity.QueryAuditLog;

public interface AsyncAuditService {

    void saveAuditLog(QueryAuditLog queryAuditLog);

    void updateAuditLog(QueryAuditLog queryAuditLog);
}