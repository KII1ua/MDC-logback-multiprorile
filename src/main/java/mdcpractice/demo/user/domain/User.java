package mdcpractice.demo.user.domain;

import jakarta.validation.constraints.NotNull;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
public class User {
    private final Long id;
    private final String userId;
    private String password;
    private String phoneNumber;
    private String name;
    private Integer age;

    private User(Long id, String userId, String password, String name, String phoneNumber, Integer age) {
        this.id = id;
        this.userId = userId;
        this.password = password;
        this.name = name;
        this.phoneNumber = phoneNumber;
        this.age = age;
    }

    public static User create(String userId, String password, String phoneNumber, String name, Integer age) {
        return new User(null, userId, password, phoneNumber, name, age);
    }

    public static User restore(Long id, String userId, String password, String phoneNumber, String name, Integer age) {
        return new User(id, userId, password, phoneNumber, name, age);
    }

    private void validateAge(int age) {
        if(age < 0) throw new IllegalArgumentException("사람의 나이가 아님");
    }
}
