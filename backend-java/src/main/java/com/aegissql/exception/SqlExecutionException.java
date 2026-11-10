package com.aegissql.exception;

public class SqlExecutionException extends RuntimeException {

    private final String errorCode;

    private final boolean retryable;

    public SqlExecutionException(
            String errorCode,
            String message,
            boolean retryable,
            Throwable cause
    ) {
        super(message, cause);
        this.errorCode = errorCode;
        this.retryable = retryable;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public boolean isRetryable() {
        return retryable;
    }
}