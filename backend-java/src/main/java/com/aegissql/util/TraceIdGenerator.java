package com.aegissql.util;

import java.util.UUID;

/**
 * 全链路请求追踪 ID 生成器
 */
public final class TraceIdGenerator {

    private TraceIdGenerator() {
    }

    public static String generate() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}