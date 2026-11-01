package com.aegissql.service.impl;

import com.aegissql.service.SessionLockService;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class SessionLockServiceImpl implements SessionLockService {

    private final RedissonClient redissonClient;

    private static final String LOCK_PREFIX="aegissql:session:";

    /**
     * 尝试获取会话锁，最多持有 30 秒
     */
    @Override
    public boolean tryLock(String sessionId) {
        RLock lock = redissonClient.getLock(LOCK_PREFIX + sessionId);

        try {
            return lock.tryLock(0, 30, TimeUnit.SECONDS);
        }catch (InterruptedException e){
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * 释放当前线程持有的会话锁
     */
    @Override
    public void unlock(String sessionId) {
        RLock lock = redissonClient.getLock(LOCK_PREFIX + sessionId);

        if (lock.isHeldByCurrentThread()) {
            lock.unlock();
        }
    }
}
