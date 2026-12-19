#!/usr/bin/env bash
set -euo pipefail

# Smoke-tests the running Late Pass backend API locally using Sambalpur -> Delhi -> Jaipur.
BASE_URL="${BASE_URL:-http://localhost:8080}"

echo "1) Health check..."
curl -fsS "${BASE_URL}/health"
echo

echo "2) Creating demo journey (Sambalpur -> Delhi -> Jaipur)..."
JOURNEY_JSON=$(curl -fsS -X POST "${BASE_URL}/api/journeys" \
  -H "Content-Type: application/json" \
  -d '{
    "origin": "Sambalpur",
    "transferStation": "Delhi",
    "destination": "Jaipur",
    "firstLeg": { "serviceType": "TRAIN", "serviceNumber": "12014", "scheduledArrival": "2026-12-20T10:00:00+05:30" },
    "connectingLeg": { "serviceType": "BUS", "serviceNumber": "RSRTC-110", "scheduledDeparture": "2026-12-20T11:00:00+05:30" },
    "transferTimeMinutes": 15
  }')
JOURNEY_ID=$(python3 -c 'import json,sys; print(json.load(sys.stdin)["journeyId"])' <<< "$JOURNEY_JSON")
echo "Created journeyId=$JOURNEY_ID"

echo "3) Checking baseline risk..."
curl -fsS "${BASE_URL}/api/journeys/${JOURNEY_ID}/risk"
echo

echo "4) Toggling heavy fog simulation ON..."
curl -fsS -X POST "${BASE_URL}/api/simulation/fog" \
  -H "Content-Type: application/json" \
  -d "{\"journeyId\":\"${JOURNEY_ID}\",\"enabled\":true,\"visibilityMeters\":45,\"simulatedDelayMinutes\":75}"
echo

echo "5) Listing alternatives..."
curl -fsS "${BASE_URL}/api/journeys/${JOURNEY_ID}/alternatives"
echo

echo "6) Generating Late Pass..."
PASS_JSON=$(curl -fsS -X POST "${BASE_URL}/api/passes" \
  -H "Content-Type: application/json" \
  -d "{\"journeyId\":\"${JOURNEY_ID}\",\"reason\":\"Dense winter fog\"}")
PASS_ID=$(python3 -c 'import json,sys; print(json.load(sys.stdin)["pass"]["passId"])' <<< "$PASS_JSON")
echo "Generated passId=$PASS_ID"

echo "7) Verifying Late Pass..."
curl -fsS "${BASE_URL}/api/passes/verify/${PASS_ID}"
echo
