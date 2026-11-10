package com.aegissql.mapper;

import com.aegissql.entity.QueryAuditLog;
import org.apache.ibatis.annotations.*;

@Mapper
public interface QueryAuditLogMapper {

    @Select("""
        SELECT id, trace_id, tenant_code, user_account,
               original_question, selected_tables, original_sql,
               secured_sql, retry_count, correction_records,
               execution_time_ms, final_status, created_at
        FROM aegis_query_audit_log
        WHERE trace_id = #{traceId}
    """)
    QueryAuditLog findByTraceId(@Param("traceId") String traceId);

    @Insert("""
    INSERT INTO aegis_query_audit_log (
        trace_id, tenant_code, user_account, original_question,
        selected_tables, original_sql, secured_sql, retry_count,
        correction_records, execution_time_ms, final_status
    ) VALUES (
        #{traceId}, #{tenantCode}, #{userAccount}, #{originalQuestion},
        #{selectedTables}, #{originalSql}, #{securedSql}, #{retryCount},
        #{correctionRecords}, #{executionTimeMs}, #{finalStatus}
    )
""")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(QueryAuditLog queryAuditLog);

    int updateByTraceId(QueryAuditLog queryAuditLog);
}

