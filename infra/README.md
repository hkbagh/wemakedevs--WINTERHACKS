# `infra` — AWS CDK Infrastructure

AWS CDK v2 (Python) stacks for deploying Late Pass onto AWS (`dev` and `prod` environments).

## Stacks
- **`LatePassDataStack-<env>` (`stacks/data_stack.py`):** Provisions four environment-scoped `PAY_PER_REQUEST` DynamoDB tables (`LatePassJourneys-<env>`, `LatePassJourneyUpdates-<env>`, `LatePassPasses-<env>`, `LatePassNotificationState-<env>`) with AWS-managed encryption, Point-in-Time Recovery, and `deletion_protection=True` + `RemovalPolicy.RETAIN` + `termination_protection=True` in `prod`.
- **`LatePassComputeStack-<env>` (`stacks/compute_stack.py`):** Provisions:
  - 2-AZ VPC (`nat_gateways=2` in `prod`, `1` in `dev`)
  - Private S3 web bucket (`LatePassWebBucket`) + CloudFront HTTPS distribution (`ResponseHeadersPolicy.SECURITY_HEADERS`, OAC) serving `apps/web/dist` (SPA fallback for `/verify/:passId`) and forwarding `/api/*` & `/health` (`OriginRequestPolicy.ALL_VIEWER_EXCEPT_HOST_HEADER`) to the ECS ALB
  - KMS-encrypted Amazon SNS alerts topic (`latepass-alerts-<env>`)
  - AWS Secrets Manager generated secrets (`PASS_SIGNING_SECRET`, `MONITOR_TRIGGER_SECRET`)
  - ECS Fargate service behind an ALB built from `backend/Dockerfile` (`desired_count=2`, `min_healthy_percent=100`, CPU auto-scaling `2–6`, `DeploymentCircuitBreaker(rollback=True)`, `30s` deregistration delay, and ALB deletion protection in `prod`)
  - Python 3.12 Event Function Lambda (`apps/monitor-lambda`) in `backend_trigger` mode (`https://<CloudFront>/api/internal/monitor/run`, `MONITOR_TRIGGER_SECRET_ARN`) with SQS DLQ and CloudWatch LogGroup
  - Amazon EventBridge Scheduler (`rate(5 minutes)`) with scoped invoke role and DLQ
  - CloudWatch Alarms on Lambda errors/throttles and ALB 5xx / unhealthy targets
  - Least-privilege IAM permissions via CDK L2 `grant*()` methods

## Deployment Commands
See the full runbook in [`documentation/aws-deployment-plan.md`](../documentation/aws-deployment-plan.md).

```bash
# 1) Build the React frontend bundle first so CDK BucketDeployment uploads apps/web/dist
cd apps/web && npm ci && npm run build && cd ../..

# 2) Synthesize, validate IAM, diff, and deploy
cd infra
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
cdk bootstrap aws://$CDK_DEFAULT_ACCOUNT/ap-south-1
cdk synth --strict -c env=dev
cdk diff -c env=dev
cdk deploy --all -c env=dev
```

> **Verification Status:** `cdk synth --strict` (`dev` & `prod`) and `aws accessanalyzer validate-policy` (on all synthesized `LatePassComputeStack-prod` IAM policies) passed with `0` errors and `0` security warnings.
