package mdcpractice.demo.user.interfaces;

import mdcpractice.demo.user.domain.User;

public record UserResponse(Long id, String userId, String name, String phoneNumber, Integer age) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUserId(), user.getName(), user.getPhoneNumber(), user.getAge());
    }
}
