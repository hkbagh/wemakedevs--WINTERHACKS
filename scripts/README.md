# `scripts` — Automation & Demo Helpers

- `create-dynamodb-tables.sh` — Creates the four Late Pass DynamoDB tables locally (DynamoDB Local) or in AWS via AWS CLI.
- `verify-local-e2e.sh` — Runs an end-to-end HTTP smoke check (`Sambalpur → Delhi → Jaipur`) against `BASE_URL` (default `http://localhost:8080`, also run against CloudFront HTTPS in CI/CD).
- `validate-cdk-iam.py` — Validates synthesized IAM policies in `infra/cdk.out/*.template.json` using AWS IAM Access Analyzer (`validate-policy`).
