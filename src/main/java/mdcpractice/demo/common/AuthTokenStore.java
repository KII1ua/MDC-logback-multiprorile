package mdcpractice.demo.common;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AuthTokenStore {
    private static final String KEY_PREFIX = "auth:";
    private static final Duration TTL = Duration.ofMinutes(30);

    private final StringRedisTemplate redisTemplate;

    public String create(String userId) {
        String token = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(KEY_PREFIX + token, userId, TTL);
        return token;
    }

    public Optional<String> findUserId(String token) {
        String key = KEY_PREFIX + token;
        String userId = redisTemplate.opsForValue().get(key);

        if(userId != null) {
            redisTemplate.expire(key, TTL);
        }

        return Optional.ofNullable(userId);
    }

    public void delete(String token) {
        redisTemplate.delete(KEY_PREFIX + token);
    }
}
