#!/usr/bin/env bash
# Optional: create the tables by hand (the app can also create them itself: LATEPASS_AUTO_CREATE_TABLES=true).
set -euo pipefail
REGION="${AWS_REGION:-ap-south-1}"
PREFIX="${LATEPASS_TABLE_PREFIX:-LatePass_}"

aws dynamodb create-table --region "$REGION" --table-name "${PREFIX}Journeys" \
  --attribute-definitions AttributeName=journeyId,AttributeType=S \
  --key-schema AttributeName=journeyId,KeyType=HASH --billing-mode PAY_PER_REQUEST

aws dynamodb create-table --region "$REGION" --table-name "${PREFIX}JourneyUpdates" \
  --attribute-definitions AttributeName=journeyId,AttributeType=S AttributeName=updateTimestamp,AttributeType=S \
  --key-schema AttributeName=journeyId,KeyType=HASH AttributeName=updateTimestamp,KeyType=RANGE \
  --billing-mode PAY_PER_REQUEST

aws dynamodb create-table --region "$REGION" --table-name "${PREFIX}LatePasses" \
  --attribute-definitions AttributeName=passId,AttributeType=S \
  --key-schema AttributeName=passId,KeyType=HASH --billing-mode PAY_PER_REQUEST

aws sns create-topic --region "$REGION" --name latepass-alerts
