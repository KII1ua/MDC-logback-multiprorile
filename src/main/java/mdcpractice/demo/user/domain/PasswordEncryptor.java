package mdcpractice.demo.user.domain;

public interface PasswordEncryptor {
    String encrypt(String rawPassword);
    boolean matches(String rawPassword, String encrypted);
}
