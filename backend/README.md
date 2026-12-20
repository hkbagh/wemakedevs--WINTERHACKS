# `backend` — Late Pass Spring Boot API

Java 21 + Spring Boot `4.2.1` REST API implementing Hexagonal Architecture (`domain` → `port` → `service` → `adapter`/`controller`).

## Quick Start (Local In-Memory Mode)
Spring Boot automatically imports `.env` / `../.env` via `spring.config.import` (`optional:file:.env[.properties],optional:file:../.env[.properties]`).

```bash
cd backend
./mvnw spring-boot:run
```
If `javac` is not on your default `PATH`, export `JAVA_HOME` to a JDK 21 installation first.

- Health Check: `GET http://localhost:8080/health` (alias `/api/health`)
- Swagger UI (local dev only): `http://localhost:8080/swagger-ui.html`

## Live Railway Data (RailCore)
Set `RAILWAY_STATUS_LIVE_URL=https://ir.railcore.tech/v1/trains/{number}/live?date={date}` and `RAILWAY_STATUS_API_KEY=<your-key>` in `.env`. `SampleTrainStatusProvider` sends `X-RailCore-Key` / `X-API-Key` and falls back to `sample-data/trains.json` on errors.

## AWS Mode (`aws` Spring Profile)
Set the following environment variables (provisioned via Secrets Manager & ECS task env in `infra/`):
- `SPRING_PROFILES_ACTIVE=aws` (enables `forward-headers-strategy: native`, disables Swagger UI by default via `SPRINGDOC_ENABLED=false`)
- `APP_STORAGE_MODE=dynamodb`
- `AWS_REGION=ap-south-1`
- `PASS_SIGNING_SECRET=<secret >= 32 chars>`
- `MONITOR_TRIGGER_SECRET=<secret >= 24 chars>`
- `SNS_ENABLED=true`
- `SNS_TOPIC_ARN=<sns-topic-arn>`

## Tests
```bash
cd backend
./mvnw -B test
```
