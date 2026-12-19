# `apps/monitor-lambda` — Scheduled Risk Monitoring Lambda

Python 3.12 AWS Lambda Event Function invoked by Amazon EventBridge Scheduler.

## Modes (`MONITOR_MODE`)
1. **`backend_trigger` (default when backend URL is provided):** Calls `POST <BACKEND_BASE_URL>/api/internal/monitor/run` with `X-Monitor-Secret` over HTTPS so core risk logic lives in one place (`backend/`).
2. **`direct_dynamodb`:** Scans `LatePassJourneys`, checks `LatePassNotificationState` to prevent duplicate alerts, publishes risk transitions to `SNS_TOPIC_ARN`, and records notification state.

## Run Unit Tests
```bash
python3 -m unittest discover -s apps/monitor-lambda/tests -p "test_*.py" -v
```
