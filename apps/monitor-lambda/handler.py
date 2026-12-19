"""AWS Lambda Event Function triggered by Amazon EventBridge Scheduler for Late Pass monitoring."""

from __future__ import annotations

import json
import logging
import os
import urllib.error
import urllib.request
from datetime import datetime, timezone
from typing import Any

logger = logging.getLogger(__name__)
logger.setLevel(logging.INFO)


def _http_trigger_backend(base_url: str, secret: str, timeout_seconds: float) -> dict[str, Any]:
    url = base_url.rstrip("/") + "/api/internal/monitor/run"
    if not (url.startswith("https://") or url.startswith("http://localhost") or url.startswith("http://127.0.0.1")):
        raise ValueError("BACKEND_BASE_URL must use https:// in AWS deployments")

    headers = {"Content-Type": "application/json", "Accept": "application/json"}
    if secret:
        headers["X-Monitor-Secret"] = secret

    req = urllib.request.Request(url=url, data=b"{}", headers=headers, method="POST")
    with urllib.request.urlopen(req, timeout=timeout_seconds) as resp:
        raw = resp.read().decode("utf-8")
        payload = json.loads(raw) if raw else {}
        return {
            "mode": "backend_trigger",
            "statusCode": resp.status,
            "result": payload,
        }


def _direct_dynamodb_check(
    dynamodb_client: Any,
    sns_client: Any,
    journeys_table: str,
    notification_table: str,
    topic_arn: str,
    now_iso: str,
) -> dict[str, Any]:
    """Lightweight serverless fallback evaluating stored journey risk transitions when backend URL is omitted."""
    response = dynamodb_client.scan(TableName=journeys_table)
    items = response.get("Items", [])
    sent = 0
    skipped = 0

    for item in items:
        journey_id = item.get("journeyId", {}).get("S")
        current_status = item.get("currentRiskStatus", {}).get("S", "UNKNOWN")
        if not journey_id or current_status not in {"WARNING", "HIGH_RISK", "MISSED"}:
            skipped += 1
            continue

        existing = dynamodb_client.get_item(
            TableName=notification_table,
            Key={"journeyId": {"S": journey_id}},
        ).get("Item", {})
        last_notified = existing.get("lastNotifiedRiskStatus", {}).get("S")
        if last_notified == current_status:
            skipped += 1
            continue

        origin = item.get("origin", {}).get("S", "")
        transfer = item.get("transferStation", {}).get("S", "")
        destination = item.get("destination", {}).get("S", "")
        sns_client.publish(
            TopicArn=topic_arn,
            Subject=f"Late Pass Alert: Connection {current_status}",
            Message=(
                f"Late Pass Scheduled Monitor Alert\n"
                f"Journey ID: {journey_id}\n"
                f"Route: {origin} -> {transfer} -> {destination}\n"
                f"Risk Status: {current_status}\n"
                f"Checked At: {now_iso}\n"
                "Note: Application-generated update, not an official railway notice."
            ),
        )
        dynamodb_client.put_item(
            TableName=notification_table,
            Item={
                "journeyId": {"S": journey_id},
                "lastNotifiedRiskStatus": {"S": current_status},
                "lastNotificationTime": {"S": now_iso},
                "notificationChannel": {"S": "SNS"},
                "notificationResult": {"S": "SENT"},
                "detail": {"S": f"Notified transition to {current_status}"},
            },
        )
        sent += 1

    return {
        "mode": "direct_dynamodb",
        "journeysScanned": len(items),
        "alertsSent": sent,
        "alertsSkipped": skipped,
        "executedAt": now_iso,
    }


def lambda_handler(event: dict[str, Any], context: Any, *, boto3_module: Any = None) -> dict[str, Any]:
    """Entry point invoked by Amazon EventBridge Scheduler."""
    mode = os.environ.get("MONITOR_MODE", "backend_trigger").strip().lower()
    timeout_seconds = float(os.environ.get("HTTP_TIMEOUT_SECONDS", "10"))
    now_iso = datetime.now(timezone.utc).isoformat()

    if mode == "backend_trigger":
        base_url = os.environ.get("BACKEND_BASE_URL", "").strip()
        if not base_url:
            raise ValueError("BACKEND_BASE_URL must be set when MONITOR_MODE=backend_trigger")
        secret = os.environ.get("MONITOR_TRIGGER_SECRET", "").strip()
        try:
            outcome = _http_trigger_backend(base_url, secret, timeout_seconds)
            logger.info("Scheduled backend monitor run succeeded: %s", json.dumps(outcome))
            return outcome
        except urllib.error.HTTPError as exc:
            logger.error("Backend monitor endpoint returned HTTP %s", exc.code)
            raise RuntimeError(f"Backend monitor check failed with HTTP {exc.code}") from exc

    if mode == "direct_dynamodb":
        if boto3_module is None:
            import boto3 as boto3_module  # type: ignore[no-redef]
        region = os.environ.get("AWS_REGION", "ap-south-1")
        ddb = boto3_module.client("dynamodb", region_name=region)
        sns = boto3_module.client("sns", region_name=region)
        outcome = _direct_dynamodb_check(
            ddb,
            sns,
            os.environ.get("DYNAMODB_JOURNEYS_TABLE", "LatePassJourneys"),
            os.environ.get("DYNAMODB_NOTIFICATION_STATE_TABLE", "LatePassNotificationState"),
            os.environ["SNS_TOPIC_ARN"],
            now_iso,
        )
        logger.info("Direct DynamoDB monitor run completed: %s", json.dumps(outcome))
        return outcome

    raise ValueError(f"Unsupported MONITOR_MODE: {mode}")
