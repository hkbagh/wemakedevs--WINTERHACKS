# `infra` — AWS CDK Infrastructure

AWS CDK v2 (Python) stacks for deploying Late Pass onto AWS.

## Stacks
- **`LatePassDataStack` (`stacks/data_stack.py`):** Provisions the four `PAY_PER_REQUEST` DynamoDB tables (`LatePassJourneys`, `LatePassJourneyUpdates`, `LatePassPasses`, `LatePassNotificationState`) with AWS-managed encryption, Point-in-Time Recovery, and `termination_protection=True` in `prod`.
- **`LatePassComputeStack` (`stacks/compute_stack.py`):** Provisions:
  - Private S3 web bucket (`LatePassWebBucket`) + CloudFront HTTPS distribution with Origin Access Control serving `apps/web/dist` (SPA fallback for `/verify/:passId`) and forwarding `/api/*` & `/health` to the ECS ALB
  - Encrypted Amazon SNS alerts topic
  - AWS Secrets Manager generated secrets (`PASS_SIGNING_SECRET`, `MONITOR_TRIGGER_SECRET`)
  - ECS Fargate service behind an ALB built from `backend/Dockerfile` with `/health` health check
  - Python 3.12 Event Function Lambda (`apps/monitor-lambda`) with SQS DLQ and CloudWatch LogGroup
  - Amazon EventBridge Scheduler (`rate(5 minutes)`) with scoped invoke role and DLQ
  - CloudWatch Alarms on Lambda errors and throttles
  - Least-privilege IAM permissions via CDK L2 `grant*()` methods

## Deployment Commands (Run Where `aws` & `cdk` CLIs Are Installed)
```bash
# 1) Build the React frontend bundle first so CDK BucketDeployment uploads apps/web/dist
cd apps/web && npm ci && npm run build && cd ../..

# 2) Deploy CDK stacks
cd infra
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
cdk bootstrap aws://$CDK_DEFAULT_ACCOUNT/$CDK_DEFAULT_REGION
cdk synth --strict
cdk diff
cdk deploy --all
```

> **IAM Policy Validation Notice:** Synthesized IAM policies were **NOT** validated with AWS IAM Access Analyzer (`validate-policy`) or `cdk synth` in this workspace because `aws` and `cdk` CLIs are not installed here. Run `cdk synth --strict`, `cdk diff`, and IAM Access Analyzer review before deploying to production.
