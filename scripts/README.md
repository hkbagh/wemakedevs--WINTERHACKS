# `scripts` — Automation & Demo Helpers

- `create-dynamodb-tables.sh` — Creates the four Late Pass DynamoDB tables locally (DynamoDB Local) or in AWS via AWS CLI.
- `verify-local-e2e.sh` — Runs an end-to-end HTTP smoke check (`Sambalpur → Delhi → Jaipur`) against `BASE_URL` (default `http://localhost:8080`).
