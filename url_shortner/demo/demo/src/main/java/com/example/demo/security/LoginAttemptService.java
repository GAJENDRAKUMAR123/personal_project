package com.example.demo.security;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    private static final String PREFIX = "login_fail:";

    private final StringRedisTemplate redisTemplate;

    public LoginAttemptService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void recordFailure(String ip) {
        String key = PREFIX + ip;
        Long attempts = redisTemplate.opsForValue().increment(key);
        if (attempts != null && attempts == 1L) {
            redisTemplate.expire(key, LOCK_DURATION);
        }
    }

    public void resetFailures(String ip) {
        redisTemplate.delete(PREFIX + ip);
    }

    public boolean isBlocked(String ip) {
        String val = redisTemplate.opsForValue().get(PREFIX + ip);
        return val != null && Integer.parseInt(val) >= MAX_ATTEMPTS;
    }
}