package com.guardian.service;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
@RequiredArgsConstructor
public class RateLimitService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    
    @Value("${rate-limit.login.max-attempts}")
    private int loginMaxAttempts;
    
    @Value("${rate-limit.login.duration-minutes}")
    private int loginDurationMinutes;
    
    @Value("${rate-limit.registration.success-per-minutes}")
    private int registrationSuccessPerMinutes;
    
    @Value("${rate-limit.registration.max-failed-attempts}")
    private int registrationMaxFailedAttempts;
    
    public boolean allowLoginAttempt(String ipAddress) {
        String key = "rate:login:" + ipAddress;
        return allowRequest(key, loginMaxAttempts, loginDurationMinutes);
    }
    
    public boolean allowRegistrationAttempt(String ipAddress, boolean isSuccess) {
        if (isSuccess) {
            String key = "rate:registration:success:" + ipAddress;
            return allowRequest(key, 1, registrationSuccessPerMinutes);
        } else {
            String key = "rate:registration:failed:" + ipAddress;
            return allowRequest(key, registrationMaxFailedAttempts, 15);
        }
    }
    
    private boolean allowRequest(String key, int capacity, int refillMinutes) {
        Bucket bucket = buckets.computeIfAbsent(key, k -> createBucket(capacity, refillMinutes));
        return bucket.tryConsume(1);
    }
    
    private Bucket createBucket(int capacity, int refillMinutes) {
        Bandwidth limit = Bandwidth.classic(
            capacity, 
            Refill.intervally(capacity, Duration.ofMinutes(refillMinutes))
        );
        return Bucket.builder()
                .addLimit(limit)
                .build();
    }
    
    public void recordFailedLogin(String ipAddress) {
        String key = "failed:login:" + ipAddress;
        incrementCounter(key, Duration.ofMinutes(30));
    }
    
    public void recordFailedRegistration(String ipAddress) {
        String key = "failed:registration:" + ipAddress;
        incrementCounter(key, Duration.ofMinutes(15));
    }
    
    public int getFailedLoginAttempts(String ipAddress) {
        String key = "failed:login:" + ipAddress;
        return getCounter(key);
    }
    
    public int getFailedRegistrationAttempts(String ipAddress) {
        String key = "failed:registration:" + ipAddress;
        return getCounter(key);
    }
    
    public void resetFailedAttempts(String ipAddress, String type) {
        String key = "failed:" + type + ":" + ipAddress;
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("Redis connection failed, skipping counter reset for key: {}", key);
        }
    }
    
    private void incrementCounter(String key, Duration expiration) {
        try {
            redisTemplate.opsForValue().increment(key);
            redisTemplate.expire(key, expiration);
        } catch (Exception e) {
            log.warn("Redis connection failed, skipping counter increment for key: {}", key);
        }
    }

    private int getCounter(String key) {
        try {
            Object value = redisTemplate.opsForValue().get(key);
            return value != null ? Integer.parseInt(value.toString()) : 0;
        } catch (Exception e) {
            log.warn("Redis connection failed, returning 0 for key: {}", key);
            return 0;
        }
    }
    
    public boolean isIpBlocked(String ipAddress) {
        int failedLogins = getFailedLoginAttempts(ipAddress);
        return failedLogins >= loginMaxAttempts;
    }
}
