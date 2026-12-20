# CI/CD Pipeline Plan & Implementation Steps — Late Pass

**Target Platform:** GitHub Actions + AWS OIDC + AWS CDK v2 (`infra/`)  
**Branch Strategy:** Trunk-based (`master` deployable; feature PRs run full CI before merge)

---

## 1. Pipeline Architecture

```mermaid
flowchart LR
    PR[Pull Request / Push] --> CI[CI Quality Gates]
    CI --> WEB[web-ci: typecheck, build, npm audit]
    CI --> API[backend-ci: Maven test, JAR package, Docker build]
    CI --> AWS[lambda-infra-ci: Python tests, cdk synth --strict]

    WEB & API & AWS --> MERGE[Push / Merge to master]
    MERGE --> DEV[Deploy dev automatically via AWS OIDC]
    DEV --> SMOKE[Live HTTPS smoke test]
    SMOKE --> GATE{Manual workflow_dispatch + prod approval}
    GATE --> PROD[Deploy prod via AWS OIDC]
    PROD --> PRODSMOKE[Prod /health + /verify smoke check]
```

> **Live `dev` Deployment:** Deployed via this pipeline on AWS (`ap-south-1`) at https://drf4dfwr4fgq3.cloudfront.net (`LatePassDataStack-dev` + `LatePassComputeStack-dev`).

### Design Principles
- **Keyless AWS Authentication:** Use **GitHub OIDC** (`aws-actions/configure-aws-credentials`) to assume a dedicated IAM deployment role—never store static `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` secrets in GitHub.
- **No Dev Shortcuts in Prod:** Never pass `--hotswap` or `--express` to `cdk deploy` in CI/CD pipelines.
- **Stateful Isolation:** `LatePassDataStack-prod` keeps `termination_protection=True` and `RemovalPolicy.RETAIN`; always run `cdk diff` before `cdk deploy`.
- **Supply-Chain & IAM Checks:** Run `npm audit --audit-level=high`, strict TypeScript checking, JUnit 5 tests, `cdk synth --strict` (`@aws-cdk/core:defaultCrossStackReferences: "weak"`), and validate synthesized IAM policies with AWS IAM Access Analyzer (`validate-policy`).

---

## 2. Pipeline Stages & Jobs

### Stage A — Continuous Integration (Pull Requests & `master`)

| Job | Working Directory | Commands | Failure Gate |
|---|---|---|---|
| `web-ci` | `apps/web` | `npm ci`, `npm run typecheck`, `npm run build`, `npm audit --audit-level=high` | Any TS error, bundle failure, or unaddressed high/critical vuln |
| `backend-ci` | `backend` | `./mvnw test`, `./mvnw package -DskipTests`, `docker build -t latepass-backend:ci .` | Any JUnit/MockMvc failure or broken container build |
| `lambda-infra-ci` | `apps/monitor-lambda`, `infra` | `python3 -m unittest` (Lambda & Infra), `pip install -r infra/requirements.txt`, `cdk synth --strict` | Any failing test or CDK synth error |

### Stage B — Continuous Deployment (`dev` on `master`, `prod` on Approval)

1. **Checkout & Frontend Build:** Build `apps/web/dist` (`npm ci && npm run build`) so CDK `BucketDeployment` uploads fresh assets to S3.
2. **Assume AWS Role via OIDC:** `aws-actions/configure-aws-credentials` with `role-to-assume: ${{ vars.AWS_DEPLOY_ROLE_ARN }}` and `aws-region: ap-south-1`.
3. **Bootstrap Check & Synth / Diff:** Run `cdk synth --strict -c env=<env>` and `cdk diff -c env=<env>`.
4. **IAM Policy Validation Gate:** `scripts/validate-cdk-iam.py` checks synthesized IAM policy documents in `infra/cdk.out/*.template.json` via `aws accessanalyzer validate-policy` and fails on any `ERROR` or `SECURITY_WARNING`.
5. **Deploy Stacks:**
   - `cdk deploy LatePassDataStack-<env> --require-approval never`
   - `cdk deploy LatePassComputeStack-<env> --require-approval never`
6. **Post-Deploy HTTPS Smoke Check:**
   - Read `PublicHttpsUrl` stack output from CloudFormation.
   - Verify `GET <PublicHttpsUrl>/health` returns HTTP `200` with `"status":"UP"`.
   - Run `BASE_URL=<PublicHttpsUrl> ./scripts/verify-local-e2e.sh` (against `dev`) or read-only `/health` + `/api/passes/verify/LP-nonexistent` check (against `prod`).

---

## 3. Step-by-Step Setup Instructions

### Step 1: Create the GitHub OIDC Identity Provider in AWS IAM
1. Open **AWS IAM → Identity providers → Add provider** (or run via AWS CLI):
   - **Provider type:** OpenID Connect
   - **Provider URL:** `https://token.actions.githubusercontent.com`
   - **Audience:** `sts.amazonaws.com`

### Step 2: Create the Least-Privilege CDK Deployment Role
1. Create an IAM role (e.g. `LatePassGitHubDeployRole` — provisioned in account `549786922431` as `arn:aws:iam::549786922431:role/LatePassGitHubDeployRole`) trusting `token.actions.githubusercontent.com` with `StringEquals` scoped strictly to `master`, `environment:dev`, and `environment:prod`:
   ```json
   "Condition": {
     "StringEquals": {
       "token.actions.githubusercontent.com:aud": "sts.amazonaws.com",
       "token.actions.githubusercontent.com:sub": [
         "repo:hkbagh@85858412/wemakedevs--WINTERHACKS@1501100606:ref:refs/heads/master",
         "repo:hkbagh@85858412/wemakedevs--WINTERHACKS@1501100606:environment:dev",
         "repo:hkbagh@85858412/wemakedevs--WINTERHACKS@1501100606:environment:prod",
         "repo:hkbagh/wemakedevs--WINTERHACKS:ref:refs/heads/master",
         "repo:hkbagh/wemakedevs--WINTERHACKS:environment:dev",
         "repo:hkbagh/wemakedevs--WINTERHACKS:environment:prod"
       ]
     }
   }
   ```
2. Attach least-privilege inline permissions (`LatePassCdkBootstrapAccess`) allowing `sts:AssumeRole` scoped to `arn:aws:iam::549786922431:role/cdk-hnb659fds-*`, `ssm:GetParameter` on `/cdk-bootstrap/*`, CloudFormation stack output reads, and `access-analyzer:ValidatePolicy`. Both trust and inline policies were checked via `aws accessanalyzer validate-policy`.

### Step 3: Bootstrap AWS CDK (Once per Account/Region)
```bash
cdk bootstrap aws://<ACCOUNT_ID>/ap-south-1 \
  --trust <ACCOUNT_ID> \
  --cloudformation-execution-policies arn:aws:iam::aws:policy/AdministratorAccess
```
*(In production accounts, replace the execution policy with a scoped permissions boundary via `--custom-permissions-boundary`.)*

### Step 4: Configure GitHub Repository Settings
1. **Environments (`Settings → Environments`):**
   - Create `dev` (auto-deploys from `master`).
   - Create `prod` and enable **Required reviewers** (at least 1 maintainer approval before deployment runs).
2. **Environment Variables (`AWS_DEPLOY_ROLE_ARN`, `AWS_REGION=ap-south-1`)** per environment.
3. **Branch Protection (`Settings → Branches` on `master`):**
   - Require pull requests before merging.
   - Require status checks `web-ci`, `backend-ci`, and `lambda-infra-ci` to pass before merging.

### Step 5: GitHub Actions Workflows (Implemented)
Two workflow files are configured under `.github/workflows/`:
1. [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) — runs `web-ci`, `backend-ci`, and `lambda-infra-ci` on `pull_request` and `push` to `master`, using `actions/setup-node@v4` (`24`, cache `npm`), `actions/setup-java@v4` (`temurin` `21`, cache `maven`), and `actions/setup-python@v5` (`3.12`).
2. [`.github/workflows/deploy.yml`](../.github/workflows/deploy.yml) — triggers `deploy-dev` automatically after `CI` succeeds on `master` (or via `workflow_dispatch` targeting `dev`), builds `apps/web` (with `VITE_CARTO_API_KEY` from `secrets` or `vars`), synthesizes CDK templates with RailCore `RAILWAY_STATUS_LIVE_URL` and Secrets Manager `latepass/railcore-api-key`, validates synthesized IAM policies via `scripts/validate-cdk-iam.py`, deploys `dev`, and runs the HTTPS smoke check. `deploy-prod` runs on release tags (`v*`) or `workflow_dispatch` (`target_env: prod`) under GitHub Environment protection.

### Step 6: Verification, Drift & Rollback Procedure
- **Weekly / Pre-release drift check:** Run `cdk drift LatePassDataStack-prod --fail` and `cdk drift LatePassComputeStack-prod --fail`.
- **Failed deployment recovery:** Inspect the first `_FAILED` CloudFormation event (`aws cloudformation describe-events --stack-name <STACK> --filters FailedEvents=true`) and fix forward or run `cdk rollback <STACK>` (note: never change stateful DynamoDB logical construct IDs without `cdk refactor`).
- **Notification verification:** Subscribe a test email/endpoint to the SNS `AlertsTopicArn` stack output ARN and verify a simulated fog transition delivers one alert without duplicate alerts on subsequent scheduled runs.
