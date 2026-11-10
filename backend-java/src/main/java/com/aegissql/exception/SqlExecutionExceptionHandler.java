package com.aegissql.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class SqlExecutionExceptionHandler {

    @ExceptionHandler(SqlExecutionException.class)
    public ResponseEntity<Map<String, Object>> handleSqlExecutionException(
            SqlExecutionException exception
    ) {
        Map<String, Object> body = new LinkedHashMap<>();

        body.put("errorCode", exception.getErrorCode());
        body.put("message", exception.getMessage());
        body.put("retryable", exception.isRetryable());

        HttpStatus status = exception.isRetryable()
                ? HttpStatus.BAD_REQUEST
                : HttpStatus.INTERNAL_SERVER_ERROR;

        return ResponseEntity.status(status).body(body);
    }
}