# 1단계: Gradle로 bootJar 빌드
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# 의존성 캐시를 위해 빌드 스크립트만 먼저 복사
COPY gradlew build.gradle settings.gradle ./
COPY gradle gradle
RUN ./gradlew dependencies --no-daemon > /dev/null 2>&1 || true

COPY src src
RUN ./gradlew bootJar --no-daemon -x test

# 2단계: JRE만 포함한 실행 이미지
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
