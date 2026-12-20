# Late Pass AWS Deployment Plan

> **For operators & agentic workers:** Execute each phase sequentially. Do **not** use `--hotswap`, `--hotswap-fallback`, or `--express` in production. Always inspect `cdk diff` before `cdk deploy`.

**Goal:** Safely bootstrap, validate, deploy, verify, and operate the production-grade **Late Pass** stack (`LatePassDataStack` + `LatePassComputeStack`) on AWS (`ap-south-1`).

**Architecture:**
- **Edge & SPA Hosting:** Amazon CloudFront (`REDIRECT_TO_HTTPS`, `ResponseHeadersPolicy.SECURITY_HEADERS`) fronting a private S3 bucket (OAC, SSE-S3, `BlockPublicAccess.BLOCK_ALL`) for the React 19 SPA (`apps/web/dist`), and reverse-proxying `/api/*` and `/health` to the backend ALB.
- **Compute & API:** Spring Boot `4.2.1` (Java 21, `aws` profile) running on ECS Fargate behind an Application Load Balancer inside a 2-AZ VPC (`nat_gateways=2` and `desired_count=2` in `prod`, `DeploymentCircuitBreaker(rollback=True)`, CPU auto-scaling, graceful 20s shutdown + 30s ALB drain, `server.forward-headers-strategy=native`).
- **Persistence & Secrets:** 4 Amazon DynamoDB `PAY_PER_REQUEST` tables (`LatePassJourneys-<env>`, `LatePassJourneyUpdates-<env>`, `LatePassPasses-<env>`, `LatePassNotificationState-<env>`) with AWS-managed encryption, PITR enabled, and `deletion_protection=True` + `RemovalPolicy.RETAIN` in `prod`; HMAC-SHA256 signing and internal monitor trigger secrets stored in AWS Secrets Manager.
- **Scheduled Monitoring & Alerts:** Amazon EventBridge Scheduler (`rate(5 minutes)`) invoking `MonitorLambda` (Python 3.12, `backend_trigger` mode calling `https://<CloudFront>/api/internal/monitor/run` with `MONITOR_TRIGGER_SECRET_ARN` fetched from Secrets Manager), publishing state-transition notifications to KMS-encrypted Amazon SNS, backed by SQS DLQs and CloudWatch Alarms.

**Spec & References:** [SPEC-late-pass-v1.md](./spec/SPEC-late-pass-v1.md), [architecture.md](./architecture.md), [cicd-pipeline-plan.md](./cicd-pipeline-plan.md), [infra/README.md](../infra/README.md)

---

## Global Constraints

- Never commit `.env`, `PASS_SIGNING_SECRET`, `MONITOR_TRIGGER_SECRET`, or static AWS keys.
- `PASS_SIGNING_SECRET` must be >= 32 characters and `MONITOR_TRIGGER_SECRET` >= 24 characters in `aws` profile (auto-generated at 48 chars by Secrets Manager in CDK).
- Never delete or rename stateful DynamoDB construct IDs (`JourneysTable`, `JourneyUpdatesTable`, `LatePassesTable`, `NotificationStateTable`) in `LatePassDataStack` without `cdk refactor`.
- `LatePassDataStack-prod` retains `termination_protection=True`, `deletion_protection=True`, and `RemovalPolicy.RETAIN`.

---

## 1. Environment Matrix (`dev` vs `prod`)

| Setting | `dev` (`-c env=dev`) | `prod` (`-c env=prod`) | Source |
|---|---|---|---|
| VPC NAT Gateways | `1` | `2` (Multi-AZ HA) | `infra/stacks/compute_stack.py` |
| ECS Fargate `desired_count` | `1` (autoscale `1–2`) | `2` (autoscale `2–6`, 70% CPU) | `infra/stacks/compute_stack.py` |
| ECS Min Healthy % | `50%` | `100%` (zero-downtime deploy) | `infra/stacks/compute_stack.py` |
| ALB Deletion Protection | `false` | `true` | `infra/stacks/compute_stack.py` |
| DynamoDB Deletion Protection | `false` | `true` | `infra/stacks/data_stack.py` |
| DynamoDB & S3 Removal Policy | `DESTROY` (`auto_delete_objects=True` on S3) | `RETAIN` (`auto_delete_objects=False`) | `data_stack.py`, `compute_stack.py` |
| Stack Termination Protection | `false` | `true` on `LatePassDataStack-prod` | `infra/app.py` |
| Lambda Log Retention | `14 days` (`DESTROY`) | `30 days` (`RETAIN`) | `infra/stacks/compute_stack.py` |

---

## 2. Pre-Deployment Checklist (Local Gate)

Run and confirm every check passes before touching AWS:

1. **Docker Daemon Running:** Required for `ecs.ContainerImage.from_asset("../backend")`.
   ```bash
   docker info >/dev/null
   ```
2. **Backend Tests & Build:**
   ```bash
   cd backend && ./mvnw -B test && ./mvnw -B package -DskipTests
   ```
3. **Frontend Typecheck, Build & Supply-Chain Audit:**
   ```bash
   cd apps/web && npm ci && npm run typecheck && npm run build && npm audit --audit-level=high
   ```
   *(Ensure `apps/web/dist/` exists before `cdk synth`/`cdk deploy` so `BucketDeployment` packages the latest bundle.)*
4. **Lambda & Infra Unit Tests:**
   ```bash
   python3 -m unittest discover -s apps/monitor-lambda/tests -v
   python3 -m unittest discover -s infra/tests -v
   ```
5. **AWS Caller Identity & Region Check:**
   ```bash
   aws sts get-caller-identity
   aws configure get region   # Expect ap-south-1
   ```

---

## 3. Phase 1 — One-Time Account & CI/CD Setup

### 3.1 Bootstrap AWS CDK
*(Account `549786922431` in `ap-south-1` is already bootstrapped with `CDKToolkit`, and the `dev` environment is live at https://drf4dfwr4fgq3.cloudfront.net.)*

```bash
ACCOUNT_ID=$(aws sts get-caller-identity --query Account --output text)
cdk bootstrap "aws://${ACCOUNT_ID}/ap-south-1" \
  --cloudformation-execution-policies arn:aws:iam::aws:policy/AdministratorAccess
```
> For strict production governance, replace `AdministratorAccess` with a custom IAM permissions boundary (`--custom-permissions-boundary <POLICY_ARN>`).

### 3.2 Configure GitHub OIDC & Repository Variables (for Automated CI/CD)
Workflows are defined in [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) and [`.github/workflows/deploy.yml`](../.github/workflows/deploy.yml):
1. OIDC Identity Provider for `https://token.actions.githubusercontent.com` (`aud`: `sts.amazonaws.com`) is provisioned on AWS account `549786922431`.
2. IAM Role `arn:aws:iam::549786922431:role/LatePassGitHubDeployRole` uses `StringEquals` on `repo:hkbagh@85858412/wemakedevs--WINTERHACKS@1501100606` (and repo-slug equivalents) for `master`, `environment:dev`, and `environment:prod`, with `sts:AssumeRole` scoped to `arn:aws:iam::549786922431:role/cdk-hnb659fds-*` and `/cdk-bootstrap/*` SSM reads.
3. In GitHub **Settings → Environments**:
   - Configure `dev` (auto-deploys after `CI` passes on `master`) and `prod` (enable **Required reviewers**, triggered explicitly via `workflow_dispatch` with `target_env=prod`).
   - Optionally set `AWS_DEPLOY_ROLE_ARN` (defaults to `arn:aws:iam::549786922431:role/LatePassGitHubDeployRole`), `AWS_REGION=ap-south-1`, and secret `VITE_CARTO_API_KEY`.
4. Enable branch protection on `master` requiring `Web CI`, `Backend CI`, and `Lambda & CDK Infra CI` status checks.

---

## 4. Phase 2 — Strict Synth, IAM Validation & Deployment

### 4.1 Synthesize CloudFormation Templates
```bash
cd infra
cdk synth --strict -c env=dev    # or -c env=prod
```

*(Optional custom domain context: pass `-c frontend_url=https://latepass.example.com -c cors_origins=https://latepass.example.com` if hosting on a custom domain.)*

### 4.2 Validate Synthesized IAM Policies with Access Analyzer
Run the automated validator against `infra/cdk.out` (also enforced in `.github/workflows/deploy.yml`):
```bash
python3 scripts/validate-cdk-iam.py infra/cdk.out
```
Confirm zero `ERROR` or `SECURITY_WARNING` findings.

### 4.3 Diff & Deploy Stateful Data Stack First
```bash
cd infra
cdk diff LatePassDataStack-prod -c env=prod
cdk deploy LatePassDataStack-prod --require-approval broadening -c env=prod
```
*(In CI, `--require-approval never` is used after PR review + `dev` soak.)*

### 4.4 Diff & Deploy Compute Stack
```bash
cd infra
cdk diff LatePassComputeStack-prod -c env=prod
cdk deploy LatePassComputeStack-prod --require-approval broadening -c env=prod
```

---

## 5. Phase 3 — Post-Deploy Configuration & Verification

### 5.1 Capture Stack Outputs
```bash
aws cloudformation describe-stacks \
  --stack-name LatePassComputeStack-prod \
  --query "Stacks[0].Outputs" \
  --output table
```
Record:
- `PublicHttpsUrl` (`https://<dist>.cloudfront.net`)
- `AlertsTopicArn`
- `MonitorFunctionArn`

### 5.2 Subscribe Test Alert Recipient to SNS
```bash
aws sns subscribe \
  --topic-arn "<AlertsTopicArn>" \
  --protocol email \
  --notification-endpoint "<your-email@example.com>"
```
Confirm the subscription email in your inbox.

### 5.3 Sync `FRONTEND_BASE_URL` (First Deploy Using Default CloudFront Domain)
On the very first deploy without a custom domain, `FRONTEND_BASE_URL` defaults to `http://localhost:5173` on the backend (the frontend UI already uses `window.location.origin` for QR generation, while backend API responses return `verificationUrl` from `FRONTEND_BASE_URL`). Once `PublicHttpsUrl` is known:
```bash
cd infra
cdk deploy LatePassComputeStack-prod \
  -c env=prod \
  -c frontend_url="<PublicHttpsUrl>" \
  -c cors_origins="<PublicHttpsUrl>"
```

### 5.4 Run Live HTTPS Verification Suite
1. **Health Check:**
   ```bash
   curl -fsS "<PublicHttpsUrl>/health"
   ```
   Confirm HTTP `200`, `"status":"UP"`, and `"dynamodb":{"status":"UP"}`.
2. **End-to-End API Flow (on `dev`):**
   ```bash
   BASE_URL="<PublicHttpsUrl>" ./scripts/verify-local-e2e.sh
   ```
   *(On `prod`, run read-only checks against `/health` and `/api/passes/verify/LP-0000000000000000` so test records are not left in production DynamoDB, or delete test records afterward.)*
3. **Verify Security Headers:**
   ```bash
   curl -fsSI "<PublicHttpsUrl>/health"
   ```
   Confirm `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Content-Security-Policy`, and `Cache-Control: no-store`.
4. **Verify Scheduled Lambda Monitor:**
   ```bash
   aws lambda invoke \
     --function-name "<MonitorFunctionArn>" \
     --payload '{}' \
     /tmp/monitor-out.json && cat /tmp/monitor-out.json
   ```
   Confirm `"mode": "backend_trigger"` and `"statusCode": 200`, and verify no errors in CloudWatch Logs (`/aws/lambda/...MonitorLambda...`).
5. **Real Phone QR Scan:**
   Open `<PublicHttpsUrl>` on a laptop, create `Sambalpur → Delhi → Jaipur`, enable **Simulate heavy fog**, click **Generate Late Pass**, and scan the QR code with a physical phone camera to verify `<PublicHttpsUrl>/verify/<passId>` loads over HTTPS with `VERIFIED_BY_LATE_PASS` and zero PII.

---

## 6. Operations, Cost Guardrails & Rollback

### 6.1 Cost Guardrails (Monthly Estimate Drivers)
- **NAT Gateways:** `1` in `dev` (~$\$32$/mo) vs `2` in `prod` (~$\$64$/mo) + data processing.
- **ECS Fargate (`512 CPU / 1024 MiB`):** `1` task in `dev`, `2` tasks in `prod`.
- **DynamoDB (`PAY_PER_REQUEST`), S3, CloudFront, Lambda, SNS:** Pay-per-use; negligible at low traffic.
- **Recommendation:** Set an AWS Budgets monthly cost alert (e.g., $\$25$ for `dev`, $\$100$ for `prod`) before leaving stacks running long-term, and run `cdk destroy LatePassComputeStack-dev LatePassDataStack-dev -c env=dev` when tearing down temporary hackathon demos.

### 6.2 Drift Detection & Rollback
- **Pre-release drift check:**
  ```bash
  cdk drift LatePassDataStack-prod --fail -c env=prod
  cdk drift LatePassComputeStack-prod --fail -c env=prod
  ```
- **Automatic ECS rollback:** `DeploymentCircuitBreaker(rollback=True)` automatically rolls back unhealthy backend container revisions.
- **CloudFormation failure recovery:**
  ```bash
  aws cloudformation describe-stack-events \
    --stack-name LatePassComputeStack-prod \
    --query "StackEvents[?ResourceStatus=='CREATE_FAILED' || ResourceStatus=='UPDATE_FAILED'][0]"
  cdk rollback LatePassComputeStack-prod
  ```
