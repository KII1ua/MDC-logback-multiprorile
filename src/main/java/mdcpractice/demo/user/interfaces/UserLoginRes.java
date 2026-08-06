package mdcpractice.demo.user.interfaces;

import mdcpractice.demo.user.domain.User;

public record UserLoginRes(String token, UserResponse user) {

    public static UserLoginRes of(String token, User user) {
        return new UserLoginRes(token, UserResponse.from(user));
    }
}
