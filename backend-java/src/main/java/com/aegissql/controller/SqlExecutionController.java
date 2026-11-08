package com.aegissql.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;

import com.aegissql.dto.SqlExecutionRequest;
import com.aegissql.service.SqlExecutionService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@RestController
@RequestMapping("/internal/sql")
@RequiredArgsConstructor
public class SqlExecutionController {

    private final SqlExecutionService sqlExecutionService;

    @Value("${aegissql.python.internal-token}")
    private String internalToken;

    @PostMapping("/execute")
    public Mono<List<Map<String, Object>>> execute(
            @RequestHeader(
                    value = "X-Internal-Token",
                    required = false
            ) String token,
            @Valid @RequestBody SqlExecutionRequest request) {

        // 验证内部服务凭证
        if (token == null || !MessageDigest.isEqual(
                internalToken.getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8))) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "无效的内部服务认证凭证"
            );
        }

        // JDBC 是阻塞操作，放到 boundedElastic 线程池执行
        return Mono.fromCallable(
                () -> sqlExecutionService.executeQuery(request)
        ).subscribeOn(Schedulers.boundedElastic());
    }
}