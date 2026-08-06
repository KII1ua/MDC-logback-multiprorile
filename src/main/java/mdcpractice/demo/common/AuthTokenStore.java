package mdcpractice.demo.common;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// 인스턴스별 JVM 메모리에만 저장되므로 N대 구성에서는 세션이 공유되지 않는다
@Component
public class AuthTokenStore {
    private final Map<String, String> tokens = new ConcurrentHashMap<>();

    public String create(String userId) {
        String token = UUID.randomUUID().toString();
        tokens.put(token, userId);
        return token;
    }

    public Optional<String> findUserId(String token) {
        return Optional.ofNullable(tokens.get(token));
    }

    public void delete(String token) {
        tokens.remove(token);
    }
}
