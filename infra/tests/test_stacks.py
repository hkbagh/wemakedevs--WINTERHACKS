import ast
import pathlib
import unittest

INFRA_DIR = pathlib.Path(__file__).resolve().parents[1]


class InfraStructureTest(unittest.TestCase):
    def test_python_cdk_files_parse_cleanly(self):
        for py_file in INFRA_DIR.rglob("*.py"):
            if any(part in {".venv", "cdk.out", "__pycache__"} for part in py_file.parts):
                continue
            source = py_file.read_text(encoding="utf-8")
            ast.parse(source, filename=str(py_file))

    def test_data_stack_defines_all_four_dynamodb_tables(self):
        src = (INFRA_DIR / "stacks" / "data_stack.py").read_text(encoding="utf-8")
        for table_name in (
            "LatePassJourneys",
            "LatePassJourneyUpdates",
            "LatePassPasses",
            "LatePassNotificationState",
        ):
            self.assertIn(table_name, src)
        self.assertIn("PAY_PER_REQUEST", src)
        self.assertIn("AWS_MANAGED", src)
        self.assertIn("deletion_protection", src)

    def test_compute_stack_uses_least_privilege_grants_health_check_and_dlq(self):
        src = (INFRA_DIR / "stacks" / "compute_stack.py").read_text(encoding="utf-8")
        self.assertNotIn('"*:*"', src)
        self.assertIn('path="/health"', src)
        self.assertIn("grant_read_write_data", src)
        self.assertIn("grant_read", src)
        self.assertIn("grant_publish", src)
        self.assertIn("grant_invoke", src)
        self.assertIn("MonitorLambdaDlq", src)
        self.assertIn("MonitorSchedulerDlq", src)
        self.assertIn("rate(5 minutes)", src)
        self.assertIn("S3BucketOrigin.with_origin_access_control", src)
        self.assertIn("ResponseHeadersPolicy.SECURITY_HEADERS", src)
        self.assertIn("REDIRECT_TO_HTTPS", src)
        self.assertIn("DeploymentCircuitBreaker", src)
        self.assertIn("Backend5xxAlarm", src)
        self.assertIn("MONITOR_TRIGGER_SECRET_ARN", src)
        self.assertIn("auto_delete_objects=not is_prod", src)


if __name__ == "__main__":
    unittest.main()
