# Multi-profile YAML 분리 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 단일 `application.yaml`을 공통 + local + prod 3파일로 분리하고, local(H2)/prod(PostgreSQL + 환경변수) 동작을 검증한다.

**Architecture:** Spring Boot의 profile-specific 파일 규약(`application-{profile}.yaml`)을 사용해 profile별 설정을 물리적으로 분리한다. `spring.profiles.default: local`로 로컬 기본값을 잡고, prod는 컨테이너에서 `SPRING_PROFILES_ACTIVE=prod`로 활성화한다. 시크릿은 yaml에 두지 않고 `${DB_URL}/${DB_USERNAME}/${DB_PASSWORD}` placeholder로만 참조한다.

**Tech Stack:** Spring Boot 4.1.0, Java 25, Gradle, H2 (runtime), PostgreSQL JDBC (runtime).

## Global Constraints

- Java 25 toolchain (`build.gradle:10-13`), Spring Boot 4.1.0 (`build.gradle:3`).
- 대상 파일 경로는 오직 `src/main/resources/` 밑이며, 파일명은 `application.yaml`, `application-local.yaml`, `application-prod.yaml` (확장자 `.yaml`, `.yml` 아님).
- yaml에 시크릿을 하드코딩하지 않는다. prod의 DB 관련 값은 반드시 `${...}` placeholder.
- 로컬 실행 시 profile을 아무 것도 지정하지 않아도 local이 동작해야 한다 (`spring.profiles.default: local`).
- `build.gradle` 및 Java 코드는 이번 계획에서 수정하지 않는다.

---

### Task 1: application.yaml 분리 및 local profile 부팅 검증

**Files:**
- Modify: `src/main/resources/application.yaml`
- Create: `src/main/resources/application-local.yaml`
- Create: `src/main/resources/application-prod.yaml`

**Interfaces:**
- Consumes: 없음 (현재 상태의 `application.yaml`)
- Produces: 3개의 yaml 파일. 이후 Task 2가 이 파일들이 존재한다는 것과 prod가 환경변수 미치환 시 실패하도록 구성되어 있다는 것을 전제로 검증한다.

- [ ] **Step 1: 기존 application.yaml을 공통 설정만 남기도록 재작성**

`src/main/resources/application.yaml`을 다음 내용으로 교체:

```yaml
spring:
  application:
    name: demo
  profiles:
    default: local
  jpa:
    open-in-view: false
    properties:
      hibernate:
        format_sql: true
```

- [ ] **Step 2: application-local.yaml 신규 생성**

`src/main/resources/application-local.yaml`를 다음 내용으로 생성:

```yaml
spring:
  datasource:
    url: jdbc:h2:mem:demo;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE
    driver-class-name: org.h2.Driver
    username: sa
    password:
  jpa:
    hibernate:
      ddl-auto: create-drop
    show-sql: true
  h2:
    console:
      enabled: true
      path: /h2-console

logging:
  level:
    org.hibernate.SQL: debug
    org.hibernate.orm.jdbc.bind: trace
```

- [ ] **Step 3: application-prod.yaml 신규 생성**

`src/main/resources/application-prod.yaml`를 다음 내용으로 생성:

```yaml
spring:
  datasource:
    url: ${DB_URL}
    driver-class-name: org.postgresql.Driver
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
    hikari:
      maximum-pool-size: 10
  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
```

- [ ] **Step 4: 파일 3개가 원하는 상태로 있는지 확인**

Run:
```bash
ls src/main/resources/application*.yaml
```

Expected 출력:
```
src/main/resources/application-local.yaml
src/main/resources/application-prod.yaml
src/main/resources/application.yaml
```

또한 다음 명령들이 정상 종료(exit 0)해야 한다:
```bash
grep -q "profiles:" src/main/resources/application.yaml
grep -q "MODE=PostgreSQL" src/main/resources/application-local.yaml
grep -q '\${DB_URL}' src/main/resources/application-prod.yaml
```

- [ ] **Step 5: 백그라운드로 local profile 부팅**

Run:
```bash
./gradlew bootRun
```
(백그라운드 실행. Bash tool의 `run_in_background: true` 사용)

- [ ] **Step 6: 부팅 로그에서 local profile 활성화 확인**

Run (부팅 완료까지 대기 후):
```bash
curl -sf http://localhost:8080/h2-console >/dev/null && echo "H2 CONSOLE OK"
```
Expected: `H2 CONSOLE OK`

그리고 애플리케이션 표준 출력에서 다음 문자열이 나와야 함:
```
The following 1 profile is active: "local"
```

- [ ] **Step 7: 부팅한 애플리케이션 종료**

백그라운드 shell을 종료(KillShell)하거나 프로세스 종료:
```bash
pkill -f 'bootRun' || true
```

- [ ] **Step 8: 커밋**

```bash
git add src/main/resources/application.yaml \
        src/main/resources/application-local.yaml \
        src/main/resources/application-prod.yaml
git commit -m "refactor(config): split application.yaml into per-profile files

- application.yaml keeps only common settings (name, profile default, jpa base)
- application-local.yaml holds H2 in-memory (PostgreSQL mode) + H2 console
- application-prod.yaml uses \${DB_URL}/\${DB_USERNAME}/\${DB_PASSWORD}
  placeholders so secrets never live in the repo or image"
```

---

### Task 2: prod profile 안전장치 검증

**Files:**
- (수정 없음 — 검증만)

**Interfaces:**
- Consumes: Task 1이 만든 `application-prod.yaml`의 `${DB_URL}` 등 placeholder
- Produces: 없음 (검증 결과만)

**목적:** 환경변수 없이 prod를 띄우면 datasource 초기화가 조용히 넘어가지 않고 명시적으로 실패해야 한다 (스펙의 "의도된 안전장치" 요구사항).

- [ ] **Step 1: 환경변수 없이 prod profile 실행 시도**

Run:
```bash
SPRING_PROFILES_ACTIVE=prod ./gradlew bootRun 2>&1 | tee /tmp/prod-boot.log
```

이 명령은 실패 종료(non-zero exit)해야 한다. Expected: 프로세스가 스스로 죽으며 커맨드 종료.

- [ ] **Step 2: 실패 로그에서 명시적 에러 확인**

Run:
```bash
grep -E "DB_URL|placeholder|Failed to configure a DataSource|Cannot load driver class: org.postgresql.Driver" /tmp/prod-boot.log
```

Expected: 최소 한 줄 이상 매치 (플레이스홀더 미치환 관련 에러 또는 datasource 초기화 실패 메시지가 로그에 명확히 남아야 함).

만약 아무 것도 매치되지 않는다면 `application-prod.yaml`이 잘못된 상태(placeholder 대신 기본값이 들어갔거나 fallback이 있음)이므로 Task 1으로 돌아가 수정.

- [ ] **Step 3: local profile은 여전히 정상인지 재확인**

Run:
```bash
./gradlew bootRun
```
(백그라운드 실행)

이후 (부팅 대기):
```bash
curl -sf http://localhost:8080/h2-console >/dev/null && echo "LOCAL STILL OK"
pkill -f 'bootRun' || true
```
Expected: `LOCAL STILL OK`

- [ ] **Step 4: 검증 완료 — 커밋할 코드 변경 없음**

이 태스크는 검증만이며 파일 변경이 없다. `git status`가 clean 이어야 함:

Run:
```bash
git status --porcelain
```
Expected: 빈 출력.

만약 이 시점에서 예상치 못한 변경이 있다면 (예: `/tmp/prod-boot.log` 외 프로젝트 파일에 변경이 있음), 원인 파악 후 필요시 수정 커밋.

---

## Self-Review

### 1. Spec coverage

스펙 섹션과 대응 태스크:

- 파일 구조 (`application.yaml` / `-local.yaml` / `-prod.yaml`) → Task 1 Step 1-3
- 각 파일 책임 (공통 / local / prod) → Task 1 Step 1-3에 전체 yaml 명시
- 환경변수 인터페이스 (DB_URL, DB_USERNAME, DB_PASSWORD, SPRING_PROFILES_ACTIVE) → Task 1 Step 3 (placeholder 정의), Task 2 (SPRING_PROFILES_ACTIVE 사용법)
- Profile 활성화 방식 (`spring.profiles.default: local` + `SPRING_PROFILES_ACTIVE=prod`) → Task 1 Step 1, Task 2 Step 1
- 검증 1 (local 정상 기동) → Task 1 Step 5-6, Task 2 Step 3
- 검증 2 (prod 환경변수 미주입 시 명시적 실패) → Task 2 Step 1-2
- 검증 3 (prod 로컬 PostgreSQL로 흉내내기) → 스펙에서 "선택"으로 명시되어 계획에서 제외

**갭 없음.**

### 2. Placeholder scan

- "TBD" / "TODO" / "implement later" — 없음
- "Add appropriate error handling" 류 — 없음
- 실제 yaml 내용이 각 Step에 완전히 명시됨
- 명령어와 기대 출력이 각 검증 스텝에 구체적으로 명시됨

### 3. Type consistency

- placeholder 이름 `${DB_URL}/${DB_USERNAME}/${DB_PASSWORD}`이 스펙, Task 1 Step 3, Task 2 Step 2에서 일관됨
- profile 이름 `local`, `prod`이 모든 곳에서 일관됨
- 파일명 (`.yaml` 확장자) 일관됨

이슈 없음.
