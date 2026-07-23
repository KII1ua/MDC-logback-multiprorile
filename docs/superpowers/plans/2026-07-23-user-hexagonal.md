# User 도메인 헥사고날 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** DDD + 헥사고날 아키텍처(포트/어댑터)로 User 도메인의 회원가입/로그인 기능을 최소 범위로 구현한다.

**Architecture:** `domain / application(port.in/out, service) / adapter(in.web, out.persistence, out.security)` 3계층 구조. 모든 외부 기술(JPA, BCrypt, HTTP)은 포트 뒤에 숨기고 의존성은 안쪽(domain)을 향한다. 도메인 모델과 JPA 영속성 모델은 분리한다.

**Tech Stack:** Java 25, Spring Boot 4.1, Spring Web MVC, Spring Data JPA, spring-security-crypto (BCrypt only), H2 (local), PostgreSQL (prod), JUnit 5 + Mockito + AssertJ.

## Global Constraints

- 패키지 루트: `mdcpractice.demo.user`
- `domain/*`는 프레임워크 어노테이션 없이 순수 POJO — `@Entity`, `@Component`, `@Autowired` 등 금지 (허용: 프로젝트 내부 port 인터페이스 참조)
- `application/*`는 어댑터/JPA/Spring Security 라이브러리에 직접 의존 금지 (허용: `@Service`, `@Transactional`, 프로젝트 내부 port/domain 참조)
- 모든 아웃바운드 포트는 인터페이스이며 어댑터가 구현한다
- 스펙 문서: `docs/superpowers/specs/2026-07-23-user-hexagonal-design.md`
- 테스트 실행: `./gradlew test` (또는 `./gradlew test --tests "<FQCN>"`)
- 비밀번호 저장: BCrypt 해시. 도메인에는 `encodedPassword` 필드만 존재
- 로그인 성공 시 `HttpSession`에 `LOGIN_USER_ID` 키로 `userId` 저장
- 세션 저장 키 상수는 `UserController.LOGIN_SESSION_KEY`

---

## Task 1: build.gradle 정리 및 spring-security-crypto 추가

**Files:**
- Modify: `build.gradle`

**Interfaces:**
- Consumes: (없음)
- Produces: 컴파일 가능한 프로젝트 + `org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder` 사용 가능

- [ ] **Step 1: 현재 build.gradle 확인**

Run: `cat build.gradle`
확인할 것:
- `implementation 'org.springframework.boot:'` (빈 좌표) 라인 존재
- `spring-security-crypto` 없음

- [ ] **Step 2: build.gradle 수정**

`dependencies` 블록을 다음과 같이 교체:

```gradle
dependencies {
	implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
	implementation 'org.springframework.boot:spring-boot-starter-webmvc'
	implementation 'org.springframework.boot:spring-boot-starter-validation'
	implementation 'org.springframework.security:spring-security-crypto'
	compileOnly 'org.projectlombok:lombok'
	annotationProcessor 'org.projectlombok:lombok'
	runtimeOnly 'com.h2database:h2'
	runtimeOnly 'org.postgresql:postgresql'
	developmentOnly 'org.springframework.boot:spring-boot-h2console'
	developmentOnly 'org.springframework.boot:spring-boot-devtools'
	testImplementation 'org.springframework.boot:spring-boot-starter-data-jpa-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
	testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
	testCompileOnly 'org.projectlombok:lombok'
	testAnnotationProcessor 'org.projectlombok:lombok'
}
```

변경점: (a) 빈 좌표 라인 제거, (b) `spring-security-crypto` 추가.

- [ ] **Step 3: 의존성 해결 검증**

Run: `./gradlew dependencies --configuration compileClasspath | grep spring-security-crypto`
Expected: `spring-security-crypto` 라인이 하나 이상 출력됨

- [ ] **Step 4: 컴파일 확인**

Run: `./gradlew compileJava`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 5: 커밋**

```bash
git add build.gradle
git commit -m "build: add spring-security-crypto and remove empty dependency coord"
```

---

## Task 2: 도메인 예외 3종 + PasswordEncoderPort 정의

**Files:**
- Create: `src/main/java/mdcpractice/demo/user/domain/exception/DuplicateUserIdException.java`
- Create: `src/main/java/mdcpractice/demo/user/domain/exception/UserNotFoundException.java`
- Create: `src/main/java/mdcpractice/demo/user/domain/exception/InvalidPasswordException.java`
- Create: `src/main/java/mdcpractice/demo/user/application/port/out/PasswordEncoderPort.java`

**Interfaces:**
- Consumes: (없음)
- Produces:
  - `DuplicateUserIdException(String userId)` extends RuntimeException
  - `UserNotFoundException()` extends RuntimeException
  - `InvalidPasswordException()` extends RuntimeException
  - `PasswordEncoderPort` with `String encode(String raw)` and `boolean matches(String raw, String encoded)`

로직이 없으므로 단위 테스트는 이 태스크에서 만들지 않는다. 사용처 태스크에서 함께 검증한다.

- [ ] **Step 1: DuplicateUserIdException 작성**

```java
package mdcpractice.demo.user.domain.exception;

public class DuplicateUserIdException extends RuntimeException {
    public DuplicateUserIdException(String userId) {
        super("이미 사용 중인 아이디입니다: " + userId);
    }
}
```

- [ ] **Step 2: UserNotFoundException 작성**

```java
package mdcpractice.demo.user.domain.exception;

public class UserNotFoundException extends RuntimeException {
    public UserNotFoundException() {
        super("사용자를 찾을 수 없습니다.");
    }
}
```

- [ ] **Step 3: InvalidPasswordException 작성**

```java
package mdcpractice.demo.user.domain.exception;

public class InvalidPasswordException extends RuntimeException {
    public InvalidPasswordException() {
        super("비밀번호가 일치하지 않습니다.");
    }
}
```

- [ ] **Step 4: PasswordEncoderPort 작성**

```java
package mdcpractice.demo.user.application.port.out;

public interface PasswordEncoderPort {
    String encode(String raw);
    boolean matches(String raw, String encoded);
}
```

- [ ] **Step 5: 컴파일 확인**

Run: `./gradlew compileJava`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 6: 커밋**

```bash
git add src/main/java/mdcpractice/demo/user/domain/exception \
        src/main/java/mdcpractice/demo/user/application/port/out/PasswordEncoderPort.java
git commit -m "feat(user): add domain exceptions and PasswordEncoderPort"
```

---

## Task 3: 도메인 User (POJO) 재작성 + 단위 테스트

**Files:**
- Modify (완전 교체): `src/main/java/mdcpractice/demo/user/domain/User.java`
- Test: `src/test/java/mdcpractice/demo/user/domain/UserTest.java`

**Interfaces:**
- Consumes: `PasswordEncoderPort`, `InvalidPasswordException` (Task 2)
- Produces:
  - `User.create(String userId, String rawPassword, String phoneNumber, String name, Long age, PasswordEncoderPort encoder): User` — id는 null
  - `User.reconstitute(Long id, String userId, String encodedPassword, String phoneNumber, String name, Long age): User`
  - `User#matchesPassword(String rawPassword, PasswordEncoderPort encoder): void` — 불일치 시 `InvalidPasswordException`
  - Getters: `getId`, `getUserId`, `getEncodedPassword`, `getPhoneNumber`, `getName`, `getAge`

- [ ] **Step 1: 실패하는 테스트 작성 — UserTest.java**

```java
package mdcpractice.demo.user.domain;

import mdcpractice.demo.user.application.port.out.PasswordEncoderPort;
import mdcpractice.demo.user.domain.exception.InvalidPasswordException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class UserTest {

    private static final PasswordEncoderPort FAKE = new PasswordEncoderPort() {
        @Override public String encode(String raw) { return "ENC(" + raw + ")"; }
        @Override public boolean matches(String raw, String encoded) {
            return encoded.equals("ENC(" + raw + ")");
        }
    };

    @Test
    void create_encodesPasswordAndLeavesIdNull() {
        User user = User.create("uid", "pw", "010", "홍길동", 20L, FAKE);
        assertThat(user.getId()).isNull();
        assertThat(user.getUserId()).isEqualTo("uid");
        assertThat(user.getEncodedPassword()).isEqualTo("ENC(pw)");
        assertThat(user.getPhoneNumber()).isEqualTo("010");
        assertThat(user.getName()).isEqualTo("홍길동");
        assertThat(user.getAge()).isEqualTo(20L);
    }

    @Test
    void reconstitute_restoresAllFields() {
        User user = User.reconstitute(1L, "uid", "ENC(pw)", "010", "홍길동", 20L);
        assertThat(user.getId()).isEqualTo(1L);
        assertThat(user.getEncodedPassword()).isEqualTo("ENC(pw)");
    }

    @Test
    void matchesPassword_doesNothingWhenCorrect() {
        User user = User.create("uid", "pw", "010", "홍길동", 20L, FAKE);
        assertThatCode(() -> user.matchesPassword("pw", FAKE))
            .doesNotThrowAnyException();
    }

    @Test
    void matchesPassword_throwsWhenWrong() {
        User user = User.create("uid", "pw", "010", "홍길동", 20L, FAKE);
        assertThatThrownBy(() -> user.matchesPassword("wrong", FAKE))
            .isInstanceOf(InvalidPasswordException.class);
    }
}
```

- [ ] **Step 2: 컴파일이 안 되는 것을 확인**

Run: `./gradlew compileTestJava`
Expected: FAIL — `User.create`, `User.reconstitute`, `User.matchesPassword` 없음 (현재 User.java에는 이 메서드 없음)

- [ ] **Step 3: 기존 User.java를 POJO로 완전 교체**

```java
package mdcpractice.demo.user.domain;

import mdcpractice.demo.user.application.port.out.PasswordEncoderPort;
import mdcpractice.demo.user.domain.exception.InvalidPasswordException;

public class User {

    private final Long id;
    private final String userId;
    private final String encodedPassword;
    private final String phoneNumber;
    private final String name;
    private final Long age;

    private User(Long id, String userId, String encodedPassword,
                 String phoneNumber, String name, Long age) {
        this.id = id;
        this.userId = userId;
        this.encodedPassword = encodedPassword;
        this.phoneNumber = phoneNumber;
        this.name = name;
        this.age = age;
    }

    public static User create(String userId, String rawPassword,
                              String phoneNumber, String name, Long age,
                              PasswordEncoderPort encoder) {
        return new User(null, userId, encoder.encode(rawPassword),
                        phoneNumber, name, age);
    }

    public static User reconstitute(Long id, String userId, String encodedPassword,
                                    String phoneNumber, String name, Long age) {
        return new User(id, userId, encodedPassword, phoneNumber, name, age);
    }

    public void matchesPassword(String rawPassword, PasswordEncoderPort encoder) {
        if (!encoder.matches(rawPassword, encodedPassword)) {
            throw new InvalidPasswordException();
        }
    }

    public Long getId() { return id; }
    public String getUserId() { return userId; }
    public String getEncodedPassword() { return encodedPassword; }
    public String getPhoneNumber() { return phoneNumber; }
    public String getName() { return name; }
    public Long getAge() { return age; }
}
```

- [ ] **Step 4: 테스트 실행**

Run: `./gradlew test --tests "mdcpractice.demo.user.domain.UserTest"`
Expected: 4 tests, all PASS

- [ ] **Step 5: 커밋**

```bash
git add src/main/java/mdcpractice/demo/user/domain/User.java \
        src/test/java/mdcpractice/demo/user/domain/UserTest.java
git commit -m "feat(user): make User a POJO domain model with encode/match rules"
```

---

## Task 4: 나머지 포트(인바운드 2세트 + 아웃바운드 2개) 정의

**Files:**
- Create: `src/main/java/mdcpractice/demo/user/application/port/in/SignUpCommand.java`
- Create: `src/main/java/mdcpractice/demo/user/application/port/in/SignUpUseCase.java`
- Create: `src/main/java/mdcpractice/demo/user/application/port/in/LoginCommand.java`
- Create: `src/main/java/mdcpractice/demo/user/application/port/in/LoginUseCase.java`
- Create: `src/main/java/mdcpractice/demo/user/application/port/out/LoadUserPort.java`
- Create: `src/main/java/mdcpractice/demo/user/application/port/out/SaveUserPort.java`

**Interfaces:**
- Consumes: `User` (Task 3)
- Produces:
  - `SignUpCommand(String userId, String password, String phoneNumber, String name, Long age)` (record)
  - `SignUpUseCase#signUp(SignUpCommand): Long`
  - `LoginCommand(String userId, String password)` (record)
  - `LoginUseCase#login(LoginCommand): String`
  - `LoadUserPort#findByUserId(String): Optional<User>`, `#existsByUserId(String): boolean`
  - `SaveUserPort#save(User): User`

- [ ] **Step 1: SignUpCommand.java 작성**

```java
package mdcpractice.demo.user.application.port.in;

public record SignUpCommand(
    String userId,
    String password,
    String phoneNumber,
    String name,
    Long age
) {}
```

- [ ] **Step 2: SignUpUseCase.java 작성**

```java
package mdcpractice.demo.user.application.port.in;

public interface SignUpUseCase {
    Long signUp(SignUpCommand command);
}
```

- [ ] **Step 3: LoginCommand.java 작성**

```java
package mdcpractice.demo.user.application.port.in;

public record LoginCommand(String userId, String password) {}
```

- [ ] **Step 4: LoginUseCase.java 작성**

```java
package mdcpractice.demo.user.application.port.in;

public interface LoginUseCase {
    String login(LoginCommand command);
}
```

- [ ] **Step 5: LoadUserPort.java 작성**

```java
package mdcpractice.demo.user.application.port.out;

import mdcpractice.demo.user.domain.User;
import java.util.Optional;

public interface LoadUserPort {
    Optional<User> findByUserId(String userId);
    boolean existsByUserId(String userId);
}
```

- [ ] **Step 6: SaveUserPort.java 작성**

```java
package mdcpractice.demo.user.application.port.out;

import mdcpractice.demo.user.domain.User;

public interface SaveUserPort {
    User save(User user);
}
```

- [ ] **Step 7: 컴파일 확인**

Run: `./gradlew compileJava`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 8: 커밋**

```bash
git add src/main/java/mdcpractice/demo/user/application/port
git commit -m "feat(user): define inbound and outbound ports"
```

---

## Task 5: SignUpService + 단위 테스트

**Files:**
- Create: `src/main/java/mdcpractice/demo/user/application/service/SignUpService.java`
- Test: `src/test/java/mdcpractice/demo/user/application/service/SignUpServiceTest.java`

**Interfaces:**
- Consumes: `SignUpUseCase`, `SignUpCommand`, `LoadUserPort`, `SaveUserPort`, `PasswordEncoderPort`, `User`, `DuplicateUserIdException`
- Produces: `SignUpService implements SignUpUseCase` (`@Service`, `@Transactional`)

- [ ] **Step 1: 실패하는 테스트 작성 — SignUpServiceTest.java**

```java
package mdcpractice.demo.user.application.service;

import mdcpractice.demo.user.application.port.in.SignUpCommand;
import mdcpractice.demo.user.application.port.out.LoadUserPort;
import mdcpractice.demo.user.application.port.out.PasswordEncoderPort;
import mdcpractice.demo.user.application.port.out.SaveUserPort;
import mdcpractice.demo.user.domain.User;
import mdcpractice.demo.user.domain.exception.DuplicateUserIdException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SignUpServiceTest {

    private final LoadUserPort loadUserPort = mock(LoadUserPort.class);
    private final SaveUserPort saveUserPort = mock(SaveUserPort.class);
    private final PasswordEncoderPort encoderPort = mock(PasswordEncoderPort.class);
    private final SignUpService service = new SignUpService(loadUserPort, saveUserPort, encoderPort);

    @Test
    void signUp_throwsWhenUserIdDuplicated() {
        when(loadUserPort.existsByUserId("uid")).thenReturn(true);
        SignUpCommand cmd = new SignUpCommand("uid","pw","010","홍",20L);
        assertThatThrownBy(() -> service.signUp(cmd))
            .isInstanceOf(DuplicateUserIdException.class);
        verify(saveUserPort, never()).save(any());
    }

    @Test
    void signUp_savesUserWithEncodedPasswordAndReturnsSavedId() {
        when(loadUserPort.existsByUserId("uid")).thenReturn(false);
        when(encoderPort.encode("pw")).thenReturn("ENCODED");
        User saved = User.reconstitute(1L, "uid", "ENCODED", "010", "홍", 20L);
        when(saveUserPort.save(any(User.class))).thenReturn(saved);

        Long id = service.signUp(new SignUpCommand("uid","pw","010","홍",20L));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(saveUserPort).save(captor.capture());
        assertThat(captor.getValue().getEncodedPassword()).isEqualTo("ENCODED");
        assertThat(captor.getValue().getUserId()).isEqualTo("uid");
        assertThat(id).isEqualTo(1L);
    }
}
```

- [ ] **Step 2: 컴파일 실패 확인**

Run: `./gradlew compileTestJava`
Expected: FAIL — `SignUpService` 클래스 없음

- [ ] **Step 3: SignUpService.java 작성**

```java
package mdcpractice.demo.user.application.service;

import mdcpractice.demo.user.application.port.in.SignUpCommand;
import mdcpractice.demo.user.application.port.in.SignUpUseCase;
import mdcpractice.demo.user.application.port.out.LoadUserPort;
import mdcpractice.demo.user.application.port.out.PasswordEncoderPort;
import mdcpractice.demo.user.application.port.out.SaveUserPort;
import mdcpractice.demo.user.domain.User;
import mdcpractice.demo.user.domain.exception.DuplicateUserIdException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SignUpService implements SignUpUseCase {

    private final LoadUserPort loadUserPort;
    private final SaveUserPort saveUserPort;
    private final PasswordEncoderPort passwordEncoderPort;

    public SignUpService(LoadUserPort loadUserPort,
                        SaveUserPort saveUserPort,
                        PasswordEncoderPort passwordEncoderPort) {
        this.loadUserPort = loadUserPort;
        this.saveUserPort = saveUserPort;
        this.passwordEncoderPort = passwordEncoderPort;
    }

    @Override
    @Transactional
    public Long signUp(SignUpCommand command) {
        if (loadUserPort.existsByUserId(command.userId())) {
            throw new DuplicateUserIdException(command.userId());
        }
        User user = User.create(
            command.userId(),
            command.password(),
            command.phoneNumber(),
            command.name(),
            command.age(),
            passwordEncoderPort
        );
        return saveUserPort.save(user).getId();
    }
}
```

- [ ] **Step 4: 테스트 실행**

Run: `./gradlew test --tests "mdcpractice.demo.user.application.service.SignUpServiceTest"`
Expected: 2 tests, all PASS

- [ ] **Step 5: 커밋**

```bash
git add src/main/java/mdcpractice/demo/user/application/service/SignUpService.java \
        src/test/java/mdcpractice/demo/user/application/service/SignUpServiceTest.java
git commit -m "feat(user): add SignUpService"
```

---

## Task 6: LoginService + 단위 테스트

**Files:**
- Create: `src/main/java/mdcpractice/demo/user/application/service/LoginService.java`
- Test: `src/test/java/mdcpractice/demo/user/application/service/LoginServiceTest.java`

**Interfaces:**
- Consumes: `LoginUseCase`, `LoginCommand`, `LoadUserPort`, `PasswordEncoderPort`, `User`, `UserNotFoundException`, `InvalidPasswordException`
- Produces: `LoginService implements LoginUseCase` (`@Service`, `@Transactional(readOnly = true)`)

- [ ] **Step 1: 실패하는 테스트 작성 — LoginServiceTest.java**

```java
package mdcpractice.demo.user.application.service;

import mdcpractice.demo.user.application.port.in.LoginCommand;
import mdcpractice.demo.user.application.port.out.LoadUserPort;
import mdcpractice.demo.user.application.port.out.PasswordEncoderPort;
import mdcpractice.demo.user.domain.User;
import mdcpractice.demo.user.domain.exception.InvalidPasswordException;
import mdcpractice.demo.user.domain.exception.UserNotFoundException;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoginServiceTest {

    private final LoadUserPort loadUserPort = mock(LoadUserPort.class);
    private final PasswordEncoderPort encoderPort = mock(PasswordEncoderPort.class);
    private final LoginService service = new LoginService(loadUserPort, encoderPort);

    @Test
    void login_throwsWhenUserNotFound() {
        when(loadUserPort.findByUserId("uid")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.login(new LoginCommand("uid","pw")))
            .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void login_throwsWhenPasswordMismatch() {
        User user = User.reconstitute(1L, "uid", "ENCODED", "010", "홍", 20L);
        when(loadUserPort.findByUserId("uid")).thenReturn(Optional.of(user));
        when(encoderPort.matches("pw", "ENCODED")).thenReturn(false);
        assertThatThrownBy(() -> service.login(new LoginCommand("uid","pw")))
            .isInstanceOf(InvalidPasswordException.class);
    }

    @Test
    void login_returnsUserIdOnSuccess() {
        User user = User.reconstitute(1L, "uid", "ENCODED", "010", "홍", 20L);
        when(loadUserPort.findByUserId("uid")).thenReturn(Optional.of(user));
        when(encoderPort.matches("pw", "ENCODED")).thenReturn(true);
        assertThat(service.login(new LoginCommand("uid","pw"))).isEqualTo("uid");
    }
}
```

- [ ] **Step 2: 컴파일 실패 확인**

Run: `./gradlew compileTestJava`
Expected: FAIL — `LoginService` 클래스 없음

- [ ] **Step 3: LoginService.java 작성**

```java
package mdcpractice.demo.user.application.service;

import mdcpractice.demo.user.application.port.in.LoginCommand;
import mdcpractice.demo.user.application.port.in.LoginUseCase;
import mdcpractice.demo.user.application.port.out.LoadUserPort;
import mdcpractice.demo.user.application.port.out.PasswordEncoderPort;
import mdcpractice.demo.user.domain.User;
import mdcpractice.demo.user.domain.exception.UserNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginService implements LoginUseCase {

    private final LoadUserPort loadUserPort;
    private final PasswordEncoderPort passwordEncoderPort;

    public LoginService(LoadUserPort loadUserPort,
                        PasswordEncoderPort passwordEncoderPort) {
        this.loadUserPort = loadUserPort;
        this.passwordEncoderPort = passwordEncoderPort;
    }

    @Override
    @Transactional(readOnly = true)
    public String login(LoginCommand command) {
        User user = loadUserPort.findByUserId(command.userId())
            .orElseThrow(UserNotFoundException::new);
        user.matchesPassword(command.password(), passwordEncoderPort);
        return user.getUserId();
    }
}
```

- [ ] **Step 4: 테스트 실행**

Run: `./gradlew test --tests "mdcpractice.demo.user.application.service.LoginServiceTest"`
Expected: 3 tests, all PASS

- [ ] **Step 5: 커밋**

```bash
git add src/main/java/mdcpractice/demo/user/application/service/LoginService.java \
        src/test/java/mdcpractice/demo/user/application/service/LoginServiceTest.java
git commit -m "feat(user): add LoginService"
```

---

## Task 7: BCryptPasswordEncoderAdapter + 단위 테스트

**Files:**
- Create: `src/main/java/mdcpractice/demo/user/adapter/out/security/BCryptPasswordEncoderAdapter.java`
- Test: `src/test/java/mdcpractice/demo/user/adapter/out/security/BCryptPasswordEncoderAdapterTest.java`

**Interfaces:**
- Consumes: `PasswordEncoderPort`
- Produces: `@Component BCryptPasswordEncoderAdapter implements PasswordEncoderPort` — 실제 BCrypt 사용

- [ ] **Step 1: 실패하는 테스트 작성 — BCryptPasswordEncoderAdapterTest.java**

```java
package mdcpractice.demo.user.adapter.out.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class BCryptPasswordEncoderAdapterTest {

    private final BCryptPasswordEncoderAdapter adapter = new BCryptPasswordEncoderAdapter();

    @Test
    void encode_producesNonBlankNonEqualHash() {
        String encoded = adapter.encode("password123");
        assertThat(encoded).isNotBlank();
        assertThat(encoded).isNotEqualTo("password123");
    }

    @Test
    void matches_returnsTrueForCorrectPassword() {
        String encoded = adapter.encode("password123");
        assertThat(adapter.matches("password123", encoded)).isTrue();
    }

    @Test
    void matches_returnsFalseForWrongPassword() {
        String encoded = adapter.encode("password123");
        assertThat(adapter.matches("wrong", encoded)).isFalse();
    }
}
```

- [ ] **Step 2: 컴파일 실패 확인**

Run: `./gradlew compileTestJava`
Expected: FAIL — 어댑터 없음

- [ ] **Step 3: BCryptPasswordEncoderAdapter.java 작성**

```java
package mdcpractice.demo.user.adapter.out.security;

import mdcpractice.demo.user.application.port.out.PasswordEncoderPort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BCryptPasswordEncoderAdapter implements PasswordEncoderPort {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Override
    public String encode(String raw) {
        return encoder.encode(raw);
    }

    @Override
    public boolean matches(String raw, String encoded) {
        return encoder.matches(raw, encoded);
    }
}
```

- [ ] **Step 4: 테스트 실행**

Run: `./gradlew test --tests "mdcpractice.demo.user.adapter.out.security.BCryptPasswordEncoderAdapterTest"`
Expected: 3 tests, all PASS

- [ ] **Step 5: 커밋**

```bash
git add src/main/java/mdcpractice/demo/user/adapter/out/security \
        src/test/java/mdcpractice/demo/user/adapter/out/security
git commit -m "feat(user): add BCrypt PasswordEncoderPort adapter"
```

---

## Task 8: UserJpaEntity + UserMapper + 단위 테스트

**Files:**
- Create: `src/main/java/mdcpractice/demo/user/adapter/out/persistence/UserJpaEntity.java`
- Create: `src/main/java/mdcpractice/demo/user/adapter/out/persistence/UserMapper.java`
- Test: `src/test/java/mdcpractice/demo/user/adapter/out/persistence/UserMapperTest.java`

**Interfaces:**
- Consumes: `User`
- Produces:
  - `UserJpaEntity` (@Entity, users 테이블, userId unique)
  - `UserMapper.toJpa(User): UserJpaEntity`, `UserMapper.toDomain(UserJpaEntity): User` (package-private static methods)

- [ ] **Step 1: 실패하는 테스트 작성 — UserMapperTest.java**

```java
package mdcpractice.demo.user.adapter.out.persistence;

import mdcpractice.demo.user.domain.User;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class UserMapperTest {

    @Test
    void roundTrip_preservesAllFields() {
        User original = User.reconstitute(1L, "uid", "ENC", "010-1234-5678", "홍길동", 20L);
        UserJpaEntity jpa = UserMapper.toJpa(original);
        User back = UserMapper.toDomain(jpa);

        assertThat(back.getId()).isEqualTo(1L);
        assertThat(back.getUserId()).isEqualTo("uid");
        assertThat(back.getEncodedPassword()).isEqualTo("ENC");
        assertThat(back.getPhoneNumber()).isEqualTo("010-1234-5678");
        assertThat(back.getName()).isEqualTo("홍길동");
        assertThat(back.getAge()).isEqualTo(20L);
    }

    @Test
    void toJpa_withNullId_producesEntityWithNullId() {
        User newUser = User.reconstitute(null, "uid", "ENC", "010", "홍", 20L);
        UserJpaEntity jpa = UserMapper.toJpa(newUser);
        assertThat(jpa.getId()).isNull();
        assertThat(jpa.getUserId()).isEqualTo("uid");
    }
}
```

- [ ] **Step 2: 컴파일 실패 확인**

Run: `./gradlew compileTestJava`
Expected: FAIL — `UserJpaEntity`, `UserMapper` 없음

- [ ] **Step 3: UserJpaEntity.java 작성**

```java
package mdcpractice.demo.user.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(columnNames = "user_id"))
public class UserJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private String userId;

    @Column(name = "encoded_password", nullable = false)
    private String encodedPassword;

    @Column(name = "phone_number", nullable = false)
    private String phoneNumber;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Long age;

    protected UserJpaEntity() {}

    public UserJpaEntity(Long id, String userId, String encodedPassword,
                         String phoneNumber, String name, Long age) {
        this.id = id;
        this.userId = userId;
        this.encodedPassword = encodedPassword;
        this.phoneNumber = phoneNumber;
        this.name = name;
        this.age = age;
    }

    public Long getId() { return id; }
    public String getUserId() { return userId; }
    public String getEncodedPassword() { return encodedPassword; }
    public String getPhoneNumber() { return phoneNumber; }
    public String getName() { return name; }
    public Long getAge() { return age; }
}
```

- [ ] **Step 4: UserMapper.java 작성**

```java
package mdcpractice.demo.user.adapter.out.persistence;

import mdcpractice.demo.user.domain.User;

final class UserMapper {

    private UserMapper() {}

    static UserJpaEntity toJpa(User user) {
        return new UserJpaEntity(
            user.getId(),
            user.getUserId(),
            user.getEncodedPassword(),
            user.getPhoneNumber(),
            user.getName(),
            user.getAge()
        );
    }

    static User toDomain(UserJpaEntity entity) {
        return User.reconstitute(
            entity.getId(),
            entity.getUserId(),
            entity.getEncodedPassword(),
            entity.getPhoneNumber(),
            entity.getName(),
            entity.getAge()
        );
    }
}
```

- [ ] **Step 5: 테스트 실행**

Run: `./gradlew test --tests "mdcpractice.demo.user.adapter.out.persistence.UserMapperTest"`
Expected: 2 tests, all PASS

- [ ] **Step 6: 커밋**

```bash
git add src/main/java/mdcpractice/demo/user/adapter/out/persistence/UserJpaEntity.java \
        src/main/java/mdcpractice/demo/user/adapter/out/persistence/UserMapper.java \
        src/test/java/mdcpractice/demo/user/adapter/out/persistence/UserMapperTest.java
git commit -m "feat(user): add UserJpaEntity and UserMapper"
```

---

## Task 9: UserJpaRepository + UserPersistenceAdapter + @DataJpaTest

**Files:**
- Create: `src/main/java/mdcpractice/demo/user/adapter/out/persistence/UserJpaRepository.java`
- Create: `src/main/java/mdcpractice/demo/user/adapter/out/persistence/UserPersistenceAdapter.java`
- Test: `src/test/java/mdcpractice/demo/user/adapter/out/persistence/UserPersistenceAdapterTest.java`

**Interfaces:**
- Consumes: `LoadUserPort`, `SaveUserPort`, `User`, `UserJpaEntity`, `UserMapper`
- Produces: `@Component UserPersistenceAdapter implements LoadUserPort, SaveUserPort`

- [ ] **Step 1: 실패하는 테스트 작성 — UserPersistenceAdapterTest.java**

```java
package mdcpractice.demo.user.adapter.out.persistence;

import mdcpractice.demo.user.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Import(UserPersistenceAdapter.class)
class UserPersistenceAdapterTest {

    @Autowired UserPersistenceAdapter adapter;

    @Test
    void save_assignsIdAndReturnsUser() {
        User saved = adapter.save(User.reconstitute(null, "uid", "ENC", "010", "홍", 20L));
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getUserId()).isEqualTo("uid");
    }

    @Test
    void findByUserId_returnsSavedUser() {
        adapter.save(User.reconstitute(null, "uid", "ENC", "010", "홍", 20L));
        Optional<User> loaded = adapter.findByUserId("uid");
        assertThat(loaded).isPresent();
        assertThat(loaded.get().getEncodedPassword()).isEqualTo("ENC");
    }

    @Test
    void findByUserId_returnsEmptyWhenAbsent() {
        assertThat(adapter.findByUserId("nope")).isEmpty();
    }

    @Test
    void existsByUserId_reflectsSavedState() {
        assertThat(adapter.existsByUserId("uid")).isFalse();
        adapter.save(User.reconstitute(null, "uid", "ENC", "010", "홍", 20L));
        assertThat(adapter.existsByUserId("uid")).isTrue();
    }
}
```

- [ ] **Step 2: 컴파일 실패 확인**

Run: `./gradlew compileTestJava`
Expected: FAIL — `UserJpaRepository`, `UserPersistenceAdapter` 없음

- [ ] **Step 3: UserJpaRepository.java 작성**

```java
package mdcpractice.demo.user.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserJpaRepository extends JpaRepository<UserJpaEntity, Long> {
    Optional<UserJpaEntity> findByUserId(String userId);
    boolean existsByUserId(String userId);
}
```

- [ ] **Step 4: UserPersistenceAdapter.java 작성**

```java
package mdcpractice.demo.user.adapter.out.persistence;

import mdcpractice.demo.user.application.port.out.LoadUserPort;
import mdcpractice.demo.user.application.port.out.SaveUserPort;
import mdcpractice.demo.user.domain.User;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class UserPersistenceAdapter implements LoadUserPort, SaveUserPort {

    private final UserJpaRepository repository;

    public UserPersistenceAdapter(UserJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<User> findByUserId(String userId) {
        return repository.findByUserId(userId).map(UserMapper::toDomain);
    }

    @Override
    public boolean existsByUserId(String userId) {
        return repository.existsByUserId(userId);
    }

    @Override
    public User save(User user) {
        UserJpaEntity entity = UserMapper.toJpa(user);
        UserJpaEntity saved = repository.save(entity);
        return UserMapper.toDomain(saved);
    }
}
```

- [ ] **Step 5: 테스트 실행**

Run: `./gradlew test --tests "mdcpractice.demo.user.adapter.out.persistence.UserPersistenceAdapterTest"`
Expected: 4 tests, all PASS

- [ ] **Step 6: 커밋**

```bash
git add src/main/java/mdcpractice/demo/user/adapter/out/persistence/UserJpaRepository.java \
        src/main/java/mdcpractice/demo/user/adapter/out/persistence/UserPersistenceAdapter.java \
        src/test/java/mdcpractice/demo/user/adapter/out/persistence/UserPersistenceAdapterTest.java
git commit -m "feat(user): add JPA repository and persistence adapter"
```

---

## Task 10: 웹 계층 (Request/Controller/ExceptionHandler) + @WebMvcTest

**Files:**
- Create: `src/main/java/mdcpractice/demo/user/adapter/in/web/SignUpRequest.java`
- Create: `src/main/java/mdcpractice/demo/user/adapter/in/web/LoginRequest.java`
- Create: `src/main/java/mdcpractice/demo/user/adapter/in/web/UserController.java`
- Create: `src/main/java/mdcpractice/demo/user/adapter/in/web/UserExceptionHandler.java`
- Test: `src/test/java/mdcpractice/demo/user/adapter/in/web/UserControllerTest.java`

**Interfaces:**
- Consumes: `SignUpUseCase`, `LoginUseCase`, 커맨드 records, 도메인 예외들
- Produces:
  - `POST /users/signup` → 201 `{ "id": <Long> }`
  - `POST /users/login` → 200, 세션에 `LOGIN_USER_ID` 저장
  - 409 `DUPLICATE_USER_ID`, 401 `LOGIN_FAILED`, 400 `VALIDATION_FAILED`
  - 상수: `UserController.LOGIN_SESSION_KEY = "LOGIN_USER_ID"`

- [ ] **Step 1: 실패하는 테스트 작성 — UserControllerTest.java**

`@MockitoBean`은 Spring Boot 4.x에서 `@MockBean`을 대체한 새 어노테이션이다.

```java
package mdcpractice.demo.user.adapter.in.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import mdcpractice.demo.user.application.port.in.LoginUseCase;
import mdcpractice.demo.user.application.port.in.SignUpUseCase;
import mdcpractice.demo.user.domain.exception.DuplicateUserIdException;
import mdcpractice.demo.user.domain.exception.InvalidPasswordException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
@Import(UserExceptionHandler.class)
class UserControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @MockitoBean SignUpUseCase signUpUseCase;
    @MockitoBean LoginUseCase loginUseCase;

    @Test
    void signUp_returns201WithId() throws Exception {
        when(signUpUseCase.signUp(any())).thenReturn(42L);
        SignUpRequest req = new SignUpRequest("uid","pw","010","홍",20L);
        mvc.perform(post("/users/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void signUp_returns409OnDuplicate() throws Exception {
        when(signUpUseCase.signUp(any())).thenThrow(new DuplicateUserIdException("uid"));
        SignUpRequest req = new SignUpRequest("uid","pw","010","홍",20L);
        mvc.perform(post("/users/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_USER_ID"));
    }

    @Test
    void signUp_returns400OnBlankFields() throws Exception {
        SignUpRequest req = new SignUpRequest("", "", "", "", null);
        mvc.perform(post("/users/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void login_returns200AndSetsSession() throws Exception {
        when(loginUseCase.login(any())).thenReturn("uid");
        LoginRequest req = new LoginRequest("uid","pw");
        mvc.perform(post("/users/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isOk())
            .andExpect(request().sessionAttribute(UserController.LOGIN_SESSION_KEY, "uid"));
    }

    @Test
    void login_returns401OnInvalidPassword() throws Exception {
        when(loginUseCase.login(any())).thenThrow(new InvalidPasswordException());
        LoginRequest req = new LoginRequest("uid","pw");
        mvc.perform(post("/users/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
    }
}
```

- [ ] **Step 2: 컴파일 실패 확인**

Run: `./gradlew compileTestJava`
Expected: FAIL — `SignUpRequest`, `LoginRequest`, `UserController`, `UserExceptionHandler` 없음

- [ ] **Step 3: SignUpRequest.java 작성**

```java
package mdcpractice.demo.user.adapter.in.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SignUpRequest(
    @NotBlank String userId,
    @NotBlank String password,
    @NotBlank String phoneNumber,
    @NotBlank String name,
    @NotNull Long age
) {}
```

- [ ] **Step 4: LoginRequest.java 작성**

```java
package mdcpractice.demo.user.adapter.in.web;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
    @NotBlank String userId,
    @NotBlank String password
) {}
```

- [ ] **Step 5: UserController.java 작성**

```java
package mdcpractice.demo.user.adapter.in.web;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import mdcpractice.demo.user.application.port.in.LoginCommand;
import mdcpractice.demo.user.application.port.in.LoginUseCase;
import mdcpractice.demo.user.application.port.in.SignUpCommand;
import mdcpractice.demo.user.application.port.in.SignUpUseCase;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/users")
public class UserController {

    public static final String LOGIN_SESSION_KEY = "LOGIN_USER_ID";

    private final SignUpUseCase signUpUseCase;
    private final LoginUseCase loginUseCase;

    public UserController(SignUpUseCase signUpUseCase, LoginUseCase loginUseCase) {
        this.signUpUseCase = signUpUseCase;
        this.loginUseCase = loginUseCase;
    }

    @PostMapping("/signup")
    public ResponseEntity<Map<String, Long>> signUp(@Valid @RequestBody SignUpRequest request) {
        Long id = signUpUseCase.signUp(new SignUpCommand(
            request.userId(), request.password(),
            request.phoneNumber(), request.name(), request.age()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id));
    }

    @PostMapping("/login")
    public ResponseEntity<Void> login(@Valid @RequestBody LoginRequest request, HttpSession session) {
        String userId = loginUseCase.login(new LoginCommand(request.userId(), request.password()));
        session.setAttribute(LOGIN_SESSION_KEY, userId);
        return ResponseEntity.ok().build();
    }
}
```

- [ ] **Step 6: UserExceptionHandler.java 작성**

```java
package mdcpractice.demo.user.adapter.in.web;

import mdcpractice.demo.user.domain.exception.DuplicateUserIdException;
import mdcpractice.demo.user.domain.exception.InvalidPasswordException;
import mdcpractice.demo.user.domain.exception.UserNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class UserExceptionHandler {

    @ExceptionHandler(DuplicateUserIdException.class)
    public ResponseEntity<Map<String, String>> handleDuplicate(DuplicateUserIdException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(Map.of("code", "DUPLICATE_USER_ID", "message", ex.getMessage()));
    }

    @ExceptionHandler({UserNotFoundException.class, InvalidPasswordException.class})
    public ResponseEntity<Map<String, String>> handleLoginFailure(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(Map.of("code", "LOGIN_FAILED",
                         "message", "아이디 또는 비밀번호가 올바르지 않습니다."));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(Map.of("code", "VALIDATION_FAILED",
                         "message", "요청 값을 확인해주세요."));
    }
}
```

- [ ] **Step 7: 테스트 실행**

Run: `./gradlew test --tests "mdcpractice.demo.user.adapter.in.web.UserControllerTest"`
Expected: 5 tests, all PASS

만약 `@MockitoBean` 임포트가 해결되지 않으면 (Spring Boot 4.1에서는 있어야 함): `spring-test` 버전을 확인. 대안으로 deprecated `import org.springframework.boot.test.mock.mockito.MockBean;` 와 `@MockBean` 을 사용할 수 있으나, 실패 원인을 우선 조사한다.

- [ ] **Step 8: 커밋**

```bash
git add src/main/java/mdcpractice/demo/user/adapter/in/web \
        src/test/java/mdcpractice/demo/user/adapter/in/web
git commit -m "feat(user): add web adapter with signup/login endpoints"
```

---

## Task 11: 전체 테스트 실행 및 수동 스모크 테스트

**Files:**
- Modify (필요 시): 없음 (검증만)

**Interfaces:**
- Consumes: 지금까지 만든 모든 파일
- Produces: 실제로 회원가입/로그인이 작동한다는 증거

- [ ] **Step 1: 전체 테스트 스위트 실행**

Run: `./gradlew test`
Expected: 모든 테스트 PASS. 총 개수:
- UserTest: 4
- SignUpServiceTest: 2
- LoginServiceTest: 3
- BCryptPasswordEncoderAdapterTest: 3
- UserMapperTest: 2
- UserPersistenceAdapterTest: 4
- UserControllerTest: 5
- DemoApplicationTests: 1 (컨텍스트 로딩)
- 합계: 24개

- [ ] **Step 2: 앱을 로컬 프로파일로 백그라운드 실행**

Run: `./gradlew bootRun` (백그라운드로)

로그에서 확인:
- `Started DemoApplication`
- 포트 8080 리스닝
- H2 콘솔 활성화 (`/h2-console`)
- 테이블 `users` 생성 SQL 출력 (`create-drop` 이므로)

- [ ] **Step 3: 회원가입 성공 스모크**

Run:
```bash
curl -sS -i -X POST http://localhost:8080/users/signup \
  -H 'Content-Type: application/json' \
  -d '{"userId":"kim","password":"secret1234","phoneNumber":"010-1111-2222","name":"김철수","age":25}'
```
Expected:
- `HTTP/1.1 201`
- body: `{"id":<숫자>}`

- [ ] **Step 4: 중복 회원가입 실패 스모크**

같은 페이로드로 다시 호출.
Expected:
- `HTTP/1.1 409`
- body: `{"code":"DUPLICATE_USER_ID", ...}`

- [ ] **Step 5: 로그인 성공 + 세션 쿠키 검증 스모크**

Run:
```bash
curl -sS -i -c /tmp/user-cookie.txt -X POST http://localhost:8080/users/login \
  -H 'Content-Type: application/json' \
  -d '{"userId":"kim","password":"secret1234"}'
```
Expected:
- `HTTP/1.1 200`
- `Set-Cookie: JSESSIONID=...`
- `/tmp/user-cookie.txt` 에 JSESSIONID 저장됨

- [ ] **Step 6: 로그인 실패 스모크**

Run:
```bash
curl -sS -i -X POST http://localhost:8080/users/login \
  -H 'Content-Type: application/json' \
  -d '{"userId":"kim","password":"wrong"}'
```
Expected:
- `HTTP/1.1 401`
- body: `{"code":"LOGIN_FAILED", ...}`

- [ ] **Step 7: 유효성 실패 스모크**

Run:
```bash
curl -sS -i -X POST http://localhost:8080/users/signup \
  -H 'Content-Type: application/json' \
  -d '{"userId":"","password":"","phoneNumber":"","name":"","age":null}'
```
Expected:
- `HTTP/1.1 400`
- body: `{"code":"VALIDATION_FAILED", ...}`

- [ ] **Step 8: 앱 종료**

백그라운드 gradle 프로세스 종료.

- [ ] **Step 9: 스모크 검증 완료 표시 커밋 (선택)**

이 태스크는 코드 변경이 없으므로 별도 커밋 없음. 문제가 발생해서 픽스가 있었다면 각 픽스마다 개별 커밋.

---

## 최종 파일 트리 확인

```
src/main/java/mdcpractice/demo/user
├── domain
│   ├── User.java                                       # POJO
│   └── exception
│       ├── DuplicateUserIdException.java
│       ├── UserNotFoundException.java
│       └── InvalidPasswordException.java
├── application
│   ├── port
│   │   ├── in
│   │   │   ├── SignUpUseCase.java
│   │   │   ├── SignUpCommand.java
│   │   │   ├── LoginUseCase.java
│   │   │   └── LoginCommand.java
│   │   └── out
│   │       ├── LoadUserPort.java
│   │       ├── SaveUserPort.java
│   │       └── PasswordEncoderPort.java
│   └── service
│       ├── SignUpService.java
│       └── LoginService.java
└── adapter
    ├── in
    │   └── web
    │       ├── UserController.java
    │       ├── SignUpRequest.java
    │       ├── LoginRequest.java
    │       └── UserExceptionHandler.java
    └── out
        ├── persistence
        │   ├── UserPersistenceAdapter.java
        │   ├── UserJpaEntity.java
        │   ├── UserJpaRepository.java
        │   └── UserMapper.java
        └── security
            └── BCryptPasswordEncoderAdapter.java
```
