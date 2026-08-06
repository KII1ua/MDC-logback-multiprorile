package mdcpractice.demo.user.application;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import mdcpractice.demo.user.domain.User;
import mdcpractice.demo.user.domain.Users;
import mdcpractice.demo.user.infrastructure.BCryptPasswordEncryptor;
import org.springframework.stereotype.Service;


@Service
@RequiredArgsConstructor
public class UserApplicationService {
    private final Users users;
    private final BCryptPasswordEncryptor encryptor;

    @Transactional
    public User register(String userId, String password, String phoneNumber, String name, Integer age) {
        if(users.existsByUserId(userId)) throw new IllegalArgumentException("이미 사용중인 아이디입니다.");

        return users.save(User.create(userId, encryptor.encrypt(password), phoneNumber, name, age));
    }

    @Transactional
    public User login(String userId, String password) {
        User user = users.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회원입니다."));

        if(!encryptor.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("비밀번호가 틀렸습니다.");
        }

        return user;
    }

    @Transactional
    public void delete(String userId) {
        User user = users.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회원입니다."));

        users.delete(user);
    }

    public User findByUserId(String userId) {
        return users.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회원입니다."));
    }
}
