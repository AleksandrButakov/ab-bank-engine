# Этап 1: Сборка приложения через Gradle
FROM amazoncorretto:21-alpine AS builder
WORKDIR /app

COPY gradlew .
COPY gradle gradle
COPY build.gradle.kts settings.gradle.kts gradle.properties ./
COPY user-service user-service
COPY scoring-conveyor scoring-conveyor
COPY loan-processing loan-processing

ARG MODULE_NAME
RUN chmod +x gradlew && ./gradlew :${MODULE_NAME}:bootJar -x test --no-daemon

# Этап 2: Чистый легкий образ для запуска
FROM amazoncorretto:21-alpine
WORKDIR /app

ARG MODULE_NAME
COPY --from=builder /app/${MODULE_NAME}/build/libs/*.jar app.jar

# Ограничиваем память JVM, чтобы 3 сервиса спокойно жили на VPS с 4 ГБ RAM
ENTRYPOINT ["java", "-Xms128m", "-Xmx384m", "-XX:+UseG1GC", "-jar", "app.jar"]
