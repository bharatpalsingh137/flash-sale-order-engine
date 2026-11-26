package com.bharatpal.flashsale.service;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.util.Collections;
import java.util.concurrent.ThreadLocalRandom;
@Component
public class RedisDistributedLock {
    private static final String UNLOCK_LUA_SCRIPT =
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";
    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> unlockScript;
    public RedisDistributedLock(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.unlockScript = new DefaultRedisScript<>(UNLOCK_LUA_SCRIPT, Long.class);
    }
    public boolean tryLock(String key, String lockToken, long ttlMillis, long maxWaitMillis) {
        long deadline = System.currentTimeMillis() + maxWaitMillis;
        while (System.currentTimeMillis() < deadline) {
            if (Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, lockToken, Duration.ofMillis(ttlMillis)))) {
                return true;
            }
            try {
                Thread.sleep(ThreadLocalRandom.current().nextLong(15, 40));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }
    public void unlock(String key, String lockToken) {
        redisTemplate.execute(unlockScript, Collections.singletonList(key), lockToken);
    }
}
