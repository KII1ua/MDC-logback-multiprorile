package mdcpractice.demo.user.domain;

import jakarta.validation.constraints.NotNull;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.Getter;

@Entity
@Getter
public class User {
    @Id @GeneratedValue
    private Long id;

    @NotNull
    private String userId;

    private String password;

    @NotNull
    private String phoneNumber;
    @NotNull
    private String name;
    @NotNull
    private Long age;
}
