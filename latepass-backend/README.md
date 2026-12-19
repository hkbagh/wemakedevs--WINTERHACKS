# Late Pass - Spring Boot backend

Java 21 · Spring Boot 3.4 · Maven · DynamoDB · SNS · Docker. Implements the API in section 14 of the project plan.

## Run locally (no AWS needed)
```bash
mvn spring-boot:run                 # http://localhost:8080  - in-memory storage, sample data
# Swagger UI:  http://localhost:8080/swagger-ui.html      Health: /actuator/health
mvn test                            # risk-engine unit tests + full demo-flow integration test
```
Frontend: copy `frontend-integration/api.js` to `src/api.js`, set `VITE_API_BASE_URL` (see `.env.example`).

## API (all under /api)
| Method | Path | Purpose |
|---|---|---|
| POST | `/journeys` | Create a two-leg journey (201) |
| GET | `/journeys/{id}` | Journey details |
| GET | `/journeys/{id}/risk` | Recalculate risk now: status, buffer, explanation, train + weather (source/timestamp), alert. Also records history and fires a state-change alert |
| GET | `/journeys/{id}/alternatives` | Next sample services from the transfer city |
| GET | `/journeys/{id}/history` | Status changes, newest first |
| GET | `/trains/{number}/status` | Train status (sample / simulation) |
| GET | `/weather?location=Delhi` | Visibility etc. (Open-Meteo, cached, sample fallback) |
| GET/POST | `/simulation/fog` | `{"enabled":true}` (+ optional `visibilityMeters`, `delayMinutes`) |
| POST | `/passes` | `{"journeyId":"...","reason":"optional"}` -> pass + `verificationUrl` for the QR (201) |
| GET | `/passes/verify/{passId}` | Public. Always 200; `verificationStatus` = `VERIFIED` / `INVALID` / `INTEGRITY_FAILED`, plus `simulation`, `thirdPartyData` |

Errors always look like `{timestamp,status,error,message,fieldErrors?}`.
Times accept `2026-12-21T10:00` (Asia/Kolkata) or a full offset, and are returned with `+05:30`.

## Design notes
- **One risk engine.** `RiskEngine` is plain Java. Fog simulation only changes its *inputs* (delay, visibility).
- **Server decides what a pass says.** Delay, source and timestamp come from the server's own assessment, never the client.
- **Integrity.** Each pass stores an HMAC-SHA256 of its canonical fields; verification recomputes it. The public response omits `journeyId` and any contact data. This proves Late Pass issued an unaltered record, not that a railway certified the delay.
- **Honest data labels.** Every train/weather/alternative item carries `source`, a timestamp and a sample/simulation/live flag. Stale (>30 min) status becomes `UNKNOWN`, never `SAFE`.
- **Alerts** go out only when the status changes into Warning/High Risk/Missed. Failed SNS delivery is logged and retried at the next check, without touching journey data.
- **Real railway API:** add the call at the top of `TrainStatusService.getStatus()` (marked EXTENSION POINT).
- Fog state and the rate limiter live in memory, so run **one instance** for the demo.

## Deploy on AWS (App Runner + DynamoDB)
1. **Secrets/config** - choose a long random `LATEPASS_SIGNING_SECRET`.
2. **IAM** - create an instance role for App Runner (trust `tasks.apprunner.amazonaws.com`) and attach `infra/iam-policy.json` (replace `ACCOUNT_ID`). To let the app create its own tables on first start, also allow `dynamodb:CreateTable`; otherwise run `infra/create-tables.sh` once and set `LATEPASS_AUTO_CREATE_TABLES=false`.
3. **Image**
   ```bash
   aws ecr create-repository --repository-name latepass-backend --region ap-south-1
   aws ecr get-login-password --region ap-south-1 | docker login --username AWS --password-stdin ACCOUNT_ID.dkr.ecr.ap-south-1.amazonaws.com
   docker build -t latepass-backend .
   docker tag latepass-backend ACCOUNT_ID.dkr.ecr.ap-south-1.amazonaws.com/latepass-backend:latest
   docker push ACCOUNT_ID.dkr.ecr.ap-south-1.amazonaws.com/latepass-backend:latest
   ```
4. **App Runner service** from that ECR image: port `8080`, health check HTTP `/actuator/health`, instance role from step 2, **min = max = 1 instance**, environment variables:

   | Variable | Value |
   |---|---|
   | `LATEPASS_STORAGE` | `dynamodb` |
   | `AWS_REGION` | `ap-south-1` |
   | `LATEPASS_SIGNING_SECRET` | your secret |
   | `LATEPASS_CORS_ORIGINS` | `https://your-app.vercel.app` (comma-separate more; `https://*.vercel.app` works) |
   | `LATEPASS_FRONTEND_URL` | `https://your-app.vercel.app` (used in the QR link) |
   | `LATEPASS_SNS_TOPIC_ARN` | optional, from `create-tables.sh` / console |

5. **SNS (optional)** - subscribe your email to the `latepass-alerts` topic and confirm it.
6. **Frontend** - set `VITE_API_BASE_URL` to the App Runner HTTPS URL on Vercel. Keep `vercel.json` so `/verify/LP-...` opens when a phone scans the QR. Test the QR on a second phone before the demo.

Alternative: Elastic Beanstalk (Java SE / Corretto 21) with the JAR from `mvn package`; it supplies `PORT` automatically.

## Not covered here
EventBridge + Lambda scheduled monitoring (plan F11, "if time permits"); PDF is generated in the browser with jsPDF per the plan.
