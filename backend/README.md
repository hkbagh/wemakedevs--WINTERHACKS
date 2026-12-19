# `backend` — Late Pass Spring Boot API

Java 21 + Spring Boot `4.2.1` REST API implementing Hexagonal Architecture (`domain` → `port` → `service` → `adapter`/`controller`).

## Quick Start (Local In-Memory Mode)
```bash
cd backend
./mvnw spring-boot:run
```
If `javac` is not on your default `PATH`, export `JAVA_HOME` to a JDK 21 installation first.

- Health Check: `GET http://localhost:8080/health` (alias `/api/health`)
- Swagger UI: `http://localhost:8080/swagger-ui.html`

## AWS Mode (`aws` Spring Profile)
Set the following environment variables (see root `.env.example`):
- `SPRING_PROFILES_ACTIVE=aws`
- `APP_STORAGE_MODE=dynamodb`
- `AWS_REGION=ap-south-1`
- `PASS_SIGNING_SECRET=<strong-random-secret>`
- `MONITOR_TRIGGER_SECRET=<strong-random-secret>`
- `SNS_ENABLED=true`
- `SNS_TOPIC_ARN=<sns-topic-arn>`

## Tests
```bash
cd backend
./mvnw test
```
