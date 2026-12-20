# `apps/monitor-lambda` — Scheduled Risk Monitoring Lambda

Python 3.12 AWS Lambda Event Function invoked by Amazon EventBridge Scheduler.

## Modes (`MONITOR_MODE`)
1. **`backend_trigger` (default in CDK `LatePassComputeStack`):** Fetches `MONITOR_TRIGGER_SECRET_ARN` from AWS Secrets Manager (cached across warm invocations) or reads `MONITOR_TRIGGER_SECRET`, and calls `POST <BACKEND_BASE_URL>/api/internal/monitor/run` over HTTPS so core risk logic lives in one place (`backend/`).
2. **`direct_dynamodb` (fallback):** Paginates `LatePassJourneys-<env>` (`LastEvaluatedKey`), checks `LatePassNotificationState-<env>` to prevent duplicate alerts, publishes risk transitions to `SNS_TOPIC_ARN`, and records `SENT`/`FAILED` notification state per journey.

## Run Unit Tests
```bash
python3 -m unittest discover -s apps/monitor-lambda/tests -p "test_*.py" -v
```
