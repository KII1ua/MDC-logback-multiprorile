package mdcpractice.demo.user.domain;

import java.util.Optional;

public interface Users {
    User save(User user);

    void delete(User user);

    Optional<User> findById(Long id);

    Optional<User> findByUserId(String userId);

    boolean existsByUserId(String userId);
}
