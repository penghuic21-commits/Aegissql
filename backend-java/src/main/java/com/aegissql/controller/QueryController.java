package com.aegissql.controller;

import com.aegissql.dto.QueryRequest;
import com.aegissql.entity.QueryAuditLog;
import com.aegissql.service.AsyncAuditService;
import com.aegissql.service.SessionLockService;
import com.aegissql.util.TraceIdGenerator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/query")
@RequiredArgsConstructor
public class QueryController {

    private final AsyncAuditService asyncAuditService;
    private final SessionLockService sessionLockService;

    @PostMapping
    public Mono<ResponseEntity<Map<String,String>>> submitQuery(@Valid @RequestBody QueryRequest request) {

        return Mono.fromCallable(()->{
            String traceId=TraceIdGenerator.generate();
            String sessionId = request.getSessionId();

            //尝试获取会话锁
            if (!sessionLockService.tryLock(sessionId)) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of(
                                "traceId",traceId,
                                "message","当前会话已有查询正在执行，请勿重复提交"
                        ));
            }
            try{
                //构建初始审计记录
                QueryAuditLog auditLog = new QueryAuditLog();
                auditLog.setTraceId(traceId);
                auditLog.setTenantCode(request.getTenantCode());
                auditLog.setOriginalQuestion(request.getQuestion());
                auditLog.setRetryCount(0);
                auditLog.setFinalStatus("PROCESSING");
                auditLog.setCreatedAt(LocalDateTime.now());

                // 异步写入审计日志
                asyncAuditService.saveAuditLog(auditLog);

                return ResponseEntity.ok(Map.of(
                        "traceId", traceId,
                        "message", "请求参数校验通过"
                ));
            }finally {
                //无论请求成功还是发生异常，都释放会话锁
                sessionLockService.unlock(sessionId);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }
}