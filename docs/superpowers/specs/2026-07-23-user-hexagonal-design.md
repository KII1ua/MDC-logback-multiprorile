# User 도메인 헥사고날 아키텍처 설계

- 작성일: 2026-07-23
- 대상: `mdcpractice.demo.user` 패키지
- 목적: DDD + 헥사고날(포트/어댑터) 패턴 학습용으로 회원가입/로그인 기능을 최소한으로 구현한다.

## 1. 배경 및 목표

사용자는 DDD + 헥사고날 아키텍처를 학습 중이며, 이 프로젝트에서 User 도메인을 정석 헥사고날 구조로 구현하고자 한다. 기능 범위는 최소한이며(회원가입, 로그인), 아키텍처 학습에 집중할 수 있는 수준으로 유지한다.

## 2. 기능 범위

- 회원가입: `POST /users/signup`
  - 필드: `userId`, `password`, `phoneNumber`, `name`, `age`
  - `userId` 중복 시 실패
  - 비밀번호는 BCrypt 해싱하여 저장
- 로그인: `POST /users/login`
  - `userId` + `password`로 검증
  - 성공 시 `HttpSession`에 `LOGIN_USER_ID` 저장
  - 실패 시 401

기능 확장(로그아웃, 회원 조회, 인증 필터 등)은 이 스펙 밖이다.

## 3. 아키텍처 원칙

- 의존성 방향은 항상 안쪽(도메인)을 향한다.
- 도메인과 애플리케이션 서비스는 프레임워크(JPA, Spring Web, Spring Security 등) 라이브러리에 직접 의존하지 않는다.
- 외부 기술은 모두 아웃바운드 포트 뒤에 숨긴다(JPA, BCrypt).
- 도메인 모델과 영속성 모델은 분리한다.

## 4. 패키지 구조

```
mdcpractice.demo.user
├── domain
│   ├── User.java                              # 순수 POJO, 도메인 규칙
│   └── exception
│       ├── DuplicateUserIdException.java
│       ├── UserNotFoundException.java
│       └── InvalidPasswordException.java
├── application
│   ├── port
│   │   ├── in
│   │   │   ├── SignUpUseCase.java
│   │   │   ├── SignUpCommand.java             # record
│   │   │   ├── LoginUseCase.java
│   │   │   └── LoginCommand.java              # record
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
    │       ├── SignUpRequest.java             # record + Bean Validation
    │       ├── LoginRequest.java              # record + Bean Validation
    │       └── UserExceptionHandler.java      # @RestControllerAdvice
    └── out
        ├── persistence
        │   ├── UserPersistenceAdapter.java    # LoadUserPort, SaveUserPort 구현
        │   ├── UserJpaEntity.java             # @Entity
        │   ├── UserJpaRepository.java         # JpaRepository
        │   └── UserMapper.java                # 도메인 <-> JPA
        └── security
            └── BCryptPasswordEncoderAdapter.java  # PasswordEncoderPort 구현
```

## 5. 컴포넌트 책임

### 5.1 domain

- `User`: 순수 POJO. JPA/Spring 어노테이션 없음. 필드는 `id`(nullable, 저장 후 채워짐), `userId`, `encodedPassword`, `phoneNumber`, `name`, `age`.
  - 정적 팩토리 `create(userId, rawPassword, phoneNumber, name, age, PasswordEncoderPort)`: 인코딩된 비밀번호로 새 도메인 인스턴스를 만든다.
  - 복원 팩토리 `reconstitute(id, userId, encodedPassword, ...)`: 영속성에서 로드할 때 사용.
  - `matchesPassword(rawPassword, PasswordEncoderPort)`: 도메인 규칙. 일치하지 않으면 `InvalidPasswordException`.
- 도메인 예외는 `RuntimeException` 하위로 두고 검사 예외는 사용하지 않는다.

### 5.2 application.port.in

- `SignUpUseCase#signUp(SignUpCommand): Long` — 저장된 User의 id 반환.
- `LoginUseCase#login(LoginCommand): String` — 세션에 저장할 `userId` 반환.
- `SignUpCommand`, `LoginCommand`는 record로 작성. 검증은 어댑터(Request) 계층에서 수행한 것으로 간주하며 커맨드는 원본 값을 그대로 담는다.

### 5.3 application.port.out

- `LoadUserPort`
  - `Optional<User> findByUserId(String userId)`
  - `boolean existsByUserId(String userId)`
- `SaveUserPort`
  - `User save(User user)` — id가 채워진 User를 반환
- `PasswordEncoderPort`
  - `String encode(String raw)`
  - `boolean matches(String raw, String encoded)`

### 5.4 application.service

- `SignUpService implements SignUpUseCase`
  - `@Service`, `@Transactional`
  - 순서: 중복 체크 → `User.create(...)` (인코더 포트 주입) → `SaveUserPort.save`
- `LoginService implements LoginUseCase`
  - `@Service`, `@Transactional(readOnly = true)`
  - 순서: `LoadUserPort.findByUserId` (없으면 `UserNotFoundException`) → `user.matchesPassword` (실패 시 `InvalidPasswordException`) → `user.getUserId()` 반환

### 5.5 adapter.in.web

- `UserController`
  - `@RestController`, `@RequestMapping("/users")`
  - `signUp(@Valid @RequestBody SignUpRequest)` → 201 Created, body에 저장된 id
  - `login(@Valid @RequestBody LoginRequest, HttpSession)` → 200 OK, 세션에 `LOGIN_USER_ID` 저장
- `SignUpRequest`, `LoginRequest`: record + `@NotBlank`/`@NotNull`. 컨트롤러가 Command로 변환.
- `UserExceptionHandler`: `@RestControllerAdvice`
  - `DuplicateUserIdException` → 409
  - `UserNotFoundException`, `InvalidPasswordException` → 401 (계정 존재 여부 노출 방지)
  - `MethodArgumentNotValidException` → 400

### 5.6 adapter.out.persistence

- `UserJpaEntity`: `@Entity`, `@Table(name = "users")`. `userId`에 유니크 제약. 필드는 도메인과 동일하되 프레임워크 어노테이션이 붙는다.
- `UserJpaRepository extends JpaRepository<UserJpaEntity, Long>`
  - `Optional<UserJpaEntity> findByUserId(String userId)`
  - `boolean existsByUserId(String userId)`
- `UserPersistenceAdapter`: `@Component`. `LoadUserPort`, `SaveUserPort` 구현. `UserMapper`로 도메인 ↔ JPA 변환.
- `UserMapper`: static 메서드 클래스. `toDomain(UserJpaEntity)`, `toJpa(User)`.

### 5.7 adapter.out.security

- `BCryptPasswordEncoderAdapter`: `@Component`. 내부에 `BCryptPasswordEncoder` 인스턴스를 두고 `PasswordEncoderPort` 구현. Spring Security의 `crypto` 모듈만 사용한다(전체 Security 스택 아님).

## 6. 데이터 흐름

### 6.1 회원가입
```
UserController.signUp(SignUpRequest)
  → SignUpUseCase.signUp(SignUpCommand)
    → SignUpService
      → LoadUserPort.existsByUserId  → 중복 시 DuplicateUserIdException
      → User.create(...)             → 내부에서 PasswordEncoderPort.encode
      → SaveUserPort.save(user)
        → UserPersistenceAdapter
          → UserMapper.toJpa
          → UserJpaRepository.save
          → UserMapper.toDomain
  ← 201 Created { "id": <저장된 id> }
```

### 6.2 로그인
```
UserController.login(LoginRequest, HttpSession)
  → LoginUseCase.login(LoginCommand)
    → LoginService
      → LoadUserPort.findByUserId    → 없으면 UserNotFoundException
      → user.matchesPassword(raw, PasswordEncoderPort)  → 불일치 시 InvalidPasswordException
  → session.setAttribute("LOGIN_USER_ID", userId)
  ← 200 OK
```

## 7. 의존성 방향

```
adapter.in.web  ─▶  application.port.in  ◀─  application.service  ─▶  application.port.out  ◀─  adapter.out.*
                                                       │
                                                       ▼
                                                     domain
```

- 도메인과 서비스는 어떤 어댑터도 알지 못한다.
- 어댑터는 포트 인터페이스에만 의존한다.

## 8. 빌드 의존성 변경

- `build.gradle`에 다음 추가:
  - `implementation 'org.springframework.security:spring-security-crypto'` (BCrypt 용도로만 사용)
- 기존 오타 수정:
  - `implementation 'org.springframework.boot:'` — 잘못된 좌표. 제거한다.
- 나머지는 그대로.

## 9. 에러 응답 형식

간단하게 유지한다.
```
{ "code": "DUPLICATE_USER_ID", "message": "..." }
```
- `DUPLICATE_USER_ID` → 409
- `LOGIN_FAILED` → 401 (`UserNotFoundException`, `InvalidPasswordException` 모두 이걸로 매핑)
- `VALIDATION_FAILED` → 400

## 10. 테스트 전략

- `domain/User`: 순수 단위 테스트.
  - 팩토리가 인코딩된 비밀번호를 저장하는지
  - `matchesPassword`가 일치/불일치를 정확히 판단하는지 (`PasswordEncoderPort`는 fake 구현 주입)
- `SignUpService`, `LoginService`: Mockito로 아웃바운드 포트 목킹.
  - 회원가입: 중복 → 예외, 정상 → 저장 호출 검증
  - 로그인: 존재하지 않음/비번 불일치/성공 시나리오
- `UserPersistenceAdapter`: `@DataJpaTest`로 통합 테스트.
- `UserController`: `@WebMvcTest` + 인바운드 포트 목킹으로 상태 코드/세션 세팅 검증.

## 11. 스코프 밖

- 로그아웃, 인증 인터셉터, 세션 저장소 커스터마이징
- Spring Security 필터 체인 도입
- 회원 조회/수정/탈퇴 API
- 리프레시 토큰, JWT
- 국제화, 상세한 에러 메시지 스키마
