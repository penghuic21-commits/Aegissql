package com.aegissql.service;

/**
 * 会话分布式锁服务
 */
public interface SessionLockService {
    /**
     * 尝试获取会话锁
     */
    boolean tryLock(String sessionId);

    /**
     * 释放会话锁
     */
    void unlock(String sessionId);
}
