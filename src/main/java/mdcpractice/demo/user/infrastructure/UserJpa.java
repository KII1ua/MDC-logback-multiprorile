package mdcpractice.demo.user.infrastructure;

import lombok.RequiredArgsConstructor;
import mdcpractice.demo.user.domain.User;
import mdcpractice.demo.user.domain.Users;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class UserJpa implements Users {

    private final UserJpaRepository delegate;

    @Override
    public User save(User user) {
        return delegate.save(UserEntity.from(user)).toDomain();
    }

    @Override
    public void delete(User user) {
        delegate.deleteById(user.getId());
    }

    @Override
    public Optional<User> findById(Long id) {
        return delegate.findById(id)
                .map(jpa -> jpa.toDomain());
    }

    @Override
    public Optional<User> findByUserId(String userId) {
        return delegate.findByUserId(userId)
                .map(jpa -> jpa.toDomain());
    }

    @Override
    public boolean existsByUserId(String userId) {
        return delegate.existsByUserId(userId);
    }
}
