#!/usr/bin/env bash
set -euo pipefail

# Strict GCP project guard — deploys StyleoAI backend ONLY to styleoai-dev
PROJECT_ID="styleoai-dev"
REGION="${REGION:-asia-south1}"
SERVICE_NAME="${SERVICE_NAME:-styleoai-backend-dev}"
STORAGE_BUCKET="${PROJECT_ID}.firebasestorage.app"

cd "$(dirname "$0")"

echo "Target GCP/Firebase Project: ${PROJECT_ID}"
echo "Region: ${REGION}"
echo "Service: ${SERVICE_NAME}"

gcloud config set project "${PROJECT_ID}"
gcloud run deploy "${SERVICE_NAME}" \
  --source . \
  --region "${REGION}" \
  --project "${PROJECT_ID}" \
  --allow-unauthenticated \
  --set-env-vars "NODE_ENV=production,ENFORCE_APP_CHECK=true,FIREBASE_PROJECT_ID=${PROJECT_ID},FIREBASE_STORAGE_BUCKET=${STORAGE_BUCKET}" \
  --set-secrets "GEMINI_API_KEY=GEMINI_API_KEY:latest,RAZORPAY_KEY_ID=RAZORPAY_KEY_ID:latest,RAZORPAY_KEY_SECRET=RAZORPAY_KEY_SECRET:latest,RAZORPAY_WEBHOOK_SECRET=RAZORPAY_WEBHOOK_SECRET:latest"

echo ""
echo "After deployment completes, copy the HTTPS service URL and pass it when building Android:"
echo "  ./gradlew :app:assembleDebug -PstyleoApiBaseUrl=https://<your-cloud-run-url>"
echo "  (or set STYLEO_API_BASE_URL in GitHub Secrets)"
