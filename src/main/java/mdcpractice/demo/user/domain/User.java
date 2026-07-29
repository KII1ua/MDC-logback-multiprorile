package mdcpractice.demo.user.domain;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class User {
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
