package mdcpractice.demo.user.infrastructure;

import jakarta.persistence.*;
import lombok.Getter;
import mdcpractice.demo.user.domain.User;

@Entity
@Table(name = "users")
@Getter
public class UserEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String userId;

    private String password;

    @Column(name = "phone_number")
    private String phoneNumber;

    private String name;

    private Integer age;

    protected UserEntity() {

    }

    public UserEntity(String userId, String password, String phoneNumber, String name, Integer age) {
        this.userId = userId;
        this.password = password;
        this.phoneNumber = phoneNumber;
        this.name = name;
        this.age = age;
    }

    public static UserEntity from(User user) {
        return new UserEntity(user.getUserId(), user.getPassword(), user.getPhoneNumber(), user.getName(), user.getAge());
    }

    public User toDomain() {
        return User.restore(id, userId, password, phoneNumber, name, age);
    }
}
