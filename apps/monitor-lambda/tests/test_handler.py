import importlib.util
import io
import json
import os
import pathlib
import unittest
from unittest.mock import MagicMock, patch

HANDLER_PATH = pathlib.Path(__file__).resolve().parents[1] / "handler.py"
SPEC = importlib.util.spec_from_file_location("monitor_handler", HANDLER_PATH)
assert SPEC and SPEC.loader
monitor_handler = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(monitor_handler)


class FakeHttpResponse:
    def __init__(self, status: int, body: dict):
        self.status = status
        self._body = json.dumps(body).encode("utf-8")

    def read(self) -> bytes:
        return self._body

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc, tb):
        return False


class MonitorLambdaTest(unittest.TestCase):
    def test_backend_trigger_sends_secret_header_and_returns_summary(self):
        captured = {}

        def fake_urlopen(req, timeout=10):
            captured["url"] = req.full_url
            captured["secret"] = req.get_header("X-monitor-secret")
            return FakeHttpResponse(200, {"journeysEvaluated": 2, "alertsSent": 1, "alertsSkipped": 1})

        with patch.dict(
            os.environ,
            {
                "MONITOR_MODE": "backend_trigger",
                "BACKEND_BASE_URL": "https://api.latepass.example.com",
                "MONITOR_TRIGGER_SECRET": "super-secret-value",
            },
            clear=False,
        ), patch("urllib.request.urlopen", side_effect=fake_urlopen):
            res = monitor_handler.lambda_handler({}, None)

        self.assertEqual(captured["url"], "https://api.latepass.example.com/api/internal/monitor/run")
        self.assertEqual(captured["secret"], "super-secret-value")
        self.assertEqual(res["statusCode"], 200)
        self.assertEqual(res["result"]["alertsSent"], 1)

    def test_backend_trigger_rejects_plain_http_non_local_url(self):
        with patch.dict(
            os.environ,
            {
                "MONITOR_MODE": "backend_trigger",
                "BACKEND_BASE_URL": "http://api.latepass.example.com",
            },
            clear=False,
        ):
            with self.assertRaises(ValueError):
                monitor_handler.lambda_handler({}, None)

    def test_direct_dynamodb_deduplicates_alerts(self):
        ddb = MagicMock()
        sns = MagicMock()
        ddb.scan.return_value = {
            "Items": [
                {
                    "journeyId": {"S": "J-1"},
                    "origin": {"S": "Sambalpur"},
                    "transferStation": {"S": "Delhi"},
                    "destination": {"S": "Jaipur"},
                    "currentRiskStatus": {"S": "HIGH_RISK"},
                },
                {
                    "journeyId": {"S": "J-2"},
                    "origin": {"S": "Sambalpur"},
                    "transferStation": {"S": "Delhi"},
                    "destination": {"S": "Agra"},
                    "currentRiskStatus": {"S": "MISSED"},
                },
            ]
        }
        ddb.get_item.side_effect = [
            {"Item": {"lastNotifiedRiskStatus": {"S": "HIGH_RISK"}}},
            {"Item": {}},
        ]

        boto3_stub = MagicMock()
        boto3_stub.client.side_effect = lambda svc, **kw: ddb if svc == "dynamodb" else sns

        with patch.dict(
            os.environ,
            {
                "MONITOR_MODE": "direct_dynamodb",
                "SNS_TOPIC_ARN": "arn:aws:sns:ap-south-1:123456789012:latepass-alerts",
            },
            clear=False,
        ):
            res = monitor_handler.lambda_handler({}, None, boto3_module=boto3_stub)

        self.assertEqual(res["journeysScanned"], 2)
        self.assertEqual(res["alertsSkipped"], 1)
        self.assertEqual(res["alertsSent"], 1)
        self.assertEqual(res["alertsFailed"], 0)
        sns.publish.assert_called_once()
        ddb.put_item.assert_called_once()

    def test_backend_trigger_fetches_secret_from_secrets_manager_and_caches(self):
        monitor_handler._SECRET_CACHE.clear()
        sm = MagicMock()
        sm.get_secret_value.return_value = {"SecretString": "sm-secret-value-123456789012"}
        boto3_stub = MagicMock()
        boto3_stub.client.return_value = sm
        captured = []

        def fake_urlopen(req, timeout=10):
            captured.append(req.get_header("X-monitor-secret"))
            return FakeHttpResponse(200, {"journeysEvaluated": 1, "alertsSent": 0, "alertsSkipped": 1})

        with patch.dict(
            os.environ,
            {
                "MONITOR_MODE": "backend_trigger",
                "BACKEND_BASE_URL": "https://d111111abcdef8.cloudfront.net",
                "MONITOR_TRIGGER_SECRET": "",
                "MONITOR_TRIGGER_SECRET_ARN": "arn:aws:secretsmanager:ap-south-1:123456789012:secret:monitor",
            },
            clear=False,
        ), patch("urllib.request.urlopen", side_effect=fake_urlopen):
            monitor_handler.lambda_handler({}, None, boto3_module=boto3_stub)
            monitor_handler.lambda_handler({}, None, boto3_module=boto3_stub)

        self.assertEqual(captured, ["sm-secret-value-123456789012", "sm-secret-value-123456789012"])
        sm.get_secret_value.assert_called_once()

    def test_direct_dynamodb_paginates_and_records_failed_sns_without_crashing(self):
        ddb = MagicMock()
        sns = MagicMock()
        ddb.scan.side_effect = [
            {
                "Items": [
                    {
                        "journeyId": {"S": "J-1"},
                        "origin": {"S": "Sambalpur"},
                        "transferStation": {"S": "Delhi"},
                        "destination": {"S": "Jaipur"},
                        "currentRiskStatus": {"S": "HIGH_RISK"},
                    }
                ],
                "LastEvaluatedKey": {"journeyId": {"S": "J-1"}},
            },
            {
                "Items": [
                    {
                        "journeyId": {"S": "J-2"},
                        "origin": {"S": "Kolkata"},
                        "transferStation": {"S": "Delhi"},
                        "destination": {"S": "Lucknow"},
                        "currentRiskStatus": {"S": "MISSED"},
                    }
                ]
            },
        ]
        ddb.get_item.return_value = {"Item": {}}
        sns.publish.side_effect = [RuntimeError("SNS unavailable"), None]

        boto3_stub = MagicMock()
        boto3_stub.client.side_effect = lambda svc, **kw: ddb if svc == "dynamodb" else sns

        with patch.dict(
            os.environ,
            {
                "MONITOR_MODE": "direct_dynamodb",
                "SNS_TOPIC_ARN": "arn:aws:sns:ap-south-1:123456789012:latepass-alerts",
            },
            clear=False,
        ):
            res = monitor_handler.lambda_handler({}, None, boto3_module=boto3_stub)

        self.assertEqual(res["journeysScanned"], 2)
        self.assertEqual(res["alertsFailed"], 1)
        self.assertEqual(res["alertsSent"], 1)
        self.assertEqual(ddb.scan.call_count, 2)
        self.assertEqual(ddb.put_item.call_count, 2)


if __name__ == "__main__":
    unittest.main()
