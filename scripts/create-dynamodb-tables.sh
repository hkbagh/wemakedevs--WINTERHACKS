#!/usr/bin/env bash
set -euo pipefail

# Bootstrap all four Late Pass DynamoDB tables on AWS or DynamoDB Local.
# Usage:
#   ./scripts/create-dynamodb-tables.sh                  # Uses default AWS CLI config
#   DYNAMODB_ENDPOINT=http://localhost:8000 ./scripts/create-dynamodb-tables.sh

AWS_REGION="${AWS_REGION:-ap-south-1}"
ENDPOINT_ARG=()
if [[ -n "${DYNAMODB_ENDPOINT:-}" ]]; then
  ENDPOINT_ARG=(--endpoint-url "${DYNAMODB_ENDPOINT}")
fi

create_table() {
  local table_name="$1"
  local hash_key="$2"
  local range_key="${3:-}"

  if aws dynamodb describe-table --table-name "$table_name" --region "$AWS_REGION" "${ENDPOINT_ARG[@]}" >/dev/null 2>&1; then
    echo "Table already exists: $table_name"
    return 0
  fi

  if [[ -n "$range_key" ]]; then
    aws dynamodb create-table \
      --table-name "$table_name" \
      --attribute-definitions "AttributeName=${hash_key},AttributeType=S" "AttributeName=${range_key},AttributeType=S" \
      --key-schema "AttributeName=${hash_key},KeyType=HASH" "AttributeName=${range_key},KeyType=RANGE" \
      --billing-mode PAY_PER_REQUEST \
      --region "$AWS_REGION" "${ENDPOINT_ARG[@]}" >/dev/null
  else
    aws dynamodb create-table \
      --table-name "$table_name" \
      --attribute-definitions "AttributeName=${hash_key},AttributeType=S" \
      --key-schema "AttributeName=${hash_key},KeyType=HASH" \
      --billing-mode PAY_PER_REQUEST \
      --region "$AWS_REGION" "${ENDPOINT_ARG[@]}" >/dev/null
  fi

  echo "Created table: $table_name"
}

create_table "${DYNAMODB_JOURNEYS_TABLE:-LatePassJourneys}" "journeyId"
create_table "${DYNAMODB_JOURNEY_UPDATES_TABLE:-LatePassJourneyUpdates}" "journeyId" "updateTimestamp"
create_table "${DYNAMODB_PASSES_TABLE:-LatePassPasses}" "passId"
create_table "${DYNAMODB_NOTIFICATION_STATE_TABLE:-LatePassNotificationState}" "journeyId"
