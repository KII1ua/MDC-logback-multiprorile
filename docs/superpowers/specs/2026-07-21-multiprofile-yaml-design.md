# Multi-profile YAML 설정 분리 설계

- 작성일: 2026-07-21
- 대상 브랜치: main
- 범위: `src/main/resources/` 하위의 Spring Boot 설정 파일 재구성

## 배경 및 목적

현재 `src/main/resources/application.yaml` 한 파일 안에 `---` 구분자로 local/prod profile이 모두 들어있다. 로컬 개발은 H2 in-memory (PostgreSQL 호환 모드), 운영은 Docker 이미지를 ECR에 올려 실행하며 DB 접속 정보는 GitHub Actions로 주입한다.

이번 작업의 목적은 두 가지다.

1. Profile별 설정을 파일 단위로 분리해 가독성과 관리성을 높인다.
2. 운영 환경의 시크릿(DB 접속 정보)이 절대 이미지·저장소에 하드코딩되지 않도록 환경변수 주입 지점을 명시적으로 정의한다.

## 스코프

포함:

- `application.yaml`, `application-local.yaml`, `application-prod.yaml` 3파일로 재구성

포함하지 않음 (별도 작업 사이클):

- `logback-spring.xml` 및 MDC 로깅 profile 분리
- `Dockerfile`, `.github/workflows/*.yml` 작성
- Profile별 통합 테스트 코드

## 파일 구조

```
src/main/resources/
├── application.yaml          # 공통 설정 + profile 기본값
├── application-local.yaml    # 로컬 개발용 (H2 in-memory)
└── application-prod.yaml     # 운영용 (PostgreSQL + 환경변수)
```

## 각 파일의 책임

### `application.yaml` (공통)

- `spring.application.name: demo`
- `spring.profiles.default: local` — 아무 profile도 활성화되지 않으면 local로 동작
- `spring.jpa.open-in-view: false`
- `spring.jpa.properties.hibernate.format_sql: true`

### `application-local.yaml`

- `spring.datasource.url: jdbc:h2:mem:demo;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE`
- `spring.datasource.driver-class-name: org.h2.Driver`
- `spring.datasource.username: sa`
- `spring.datasource.password:` (공백)
- `spring.jpa.hibernate.ddl-auto: create-drop`
- `spring.jpa.show-sql: true`
- `spring.h2.console.enabled: true`
- `spring.h2.console.path: /h2-console`
- `logging.level.org.hibernate.SQL: debug`
- `logging.level.org.hibernate.orm.jdbc.bind: trace`

### `application-prod.yaml`

- `spring.datasource.url: ${DB_URL}`
- `spring.datasource.driver-class-name: org.postgresql.Driver`
- `spring.datasource.username: ${DB_USERNAME}`
- `spring.datasource.password: ${DB_PASSWORD}`
- `spring.datasource.hikari.maximum-pool-size: 10`
- `spring.jpa.hibernate.ddl-auto: validate`
- `spring.jpa.show-sql: false`

H2 콘솔 관련 설정은 넣지 않는다 (자동으로 비활성).

## 환경변수 인터페이스 (prod)

운영 컨테이너에 반드시 세팅되어야 하는 환경변수는 다음 4개다.

| 변수 | 예시 | 출처 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` | Dockerfile `ENV` 또는 ECS task-definition |
| `DB_URL` | `jdbc:postgresql://<rds-host>:5432/<dbname>` | GitHub Actions Secrets → ECS |
| `DB_USERNAME` | `demo_app` | GitHub Actions Secrets → ECS |
| `DB_PASSWORD` | (시크릿) | GitHub Actions Secrets → ECS |

주입 경로:

```
GitHub Secrets ──► GitHub Actions workflow
                    ├─ docker build & push to ECR
                    └─ ECS task-definition register (env vars 주입)
                    ▼
                  ECS Task 컨테이너 env
                    ▼
                  Spring Boot ${DB_URL} 등 치환
```

원칙:

- yaml에는 `${...}` placeholder만 두고 실제 값은 두지 않는다.
- 시크릿은 이미지 레이어에 굽지 않는다 (Dockerfile `ENV DB_PASSWORD=...` 금지).
- 로컬에서 실수로 `SPRING_PROFILES_ACTIVE=prod`로 띄우면 환경변수 미치환으로 datasource 초기화가 실패한다. 이는 의도된 안전장치이며 조용한 fallback을 만들지 않는다.

## Profile 활성화 방식

- 로컬: 아무 것도 설정하지 않으면 `spring.profiles.default: local`에 의해 local이 활성화된다.
- 운영: 컨테이너 실행 시 `SPRING_PROFILES_ACTIVE=prod` 환경변수로 활성화한다.

이 방식은 12-factor app 관례를 따르며, 동일 이미지를 다른 환경에 재사용할 수 있게 한다.

## 검증 방법

### 1. Local profile 정상 기동

```bash
./gradlew bootRun
```

기대:

- 로그에 `The following 1 profile is active: "local"`
- `http://localhost:8080/h2-console` 접속 가능 (JDBC URL `jdbc:h2:mem:demo`, User `sa`, Password 공백)
- SQL 로그가 debug/trace 레벨로 출력

### 2. Prod profile 환경변수 미주입 시 명시적 실패

```bash
SPRING_PROFILES_ACTIVE=prod ./gradlew bootRun
```

기대: `${DB_URL}` 등이 치환되지 않아 datasource 초기화 실패. 안전장치 동작 확인.

### 3. Prod profile 로컬 검증 (선택)

로컬 PostgreSQL 컨테이너를 띄운 뒤:

```bash
SPRING_PROFILES_ACTIVE=prod \
DB_URL="jdbc:postgresql://localhost:5432/demo" \
DB_USERNAME=postgres \
DB_PASSWORD=postgres \
./gradlew bootRun
```

기대:

- 로그에 `active: "prod"`
- `/h2-console` 접속 시 404
- SQL 로그 미출력
- 스키마가 없으면 `ddl-auto=validate`가 기동을 막음 (운영 안전 동작 확인)

## 영향 범위

- 수정: `src/main/resources/application.yaml`
- 신규: `src/main/resources/application-local.yaml`, `src/main/resources/application-prod.yaml`
- 코드/의존성 변경 없음. `build.gradle`의 `com.h2database:h2`, `org.postgresql:postgresql` runtimeOnly 의존성은 이미 갖춰져 있다.
