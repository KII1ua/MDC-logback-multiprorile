package mdcpractice.demo.user.interfaces;

public record UserRegisterReq(String userId, String password, String phoneNumber, String name, Integer age) {
}
