# `apps/monitor-lambda` — Scheduled Risk Monitoring

Planned AWS Lambda function triggered by Amazon EventBridge Scheduler for Stage 2 background monitoring.

## Responsibilities
- Periodically re-check saved journeys using the shared risk rules
- Record `JourneyUpdates` in DynamoDB
- Trigger Amazon SNS notifications only when `NotificationState` shows a meaningful risk-state change

See [documentation/architecture.md](../../documentation/architecture.md) and [documentation/data-model.md](../../documentation/data-model.md).
