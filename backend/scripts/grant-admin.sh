#!/usr/bin/env bash
set -euo pipefail

# One-step, keyless initial administrator provisioning for StyleoAI.
# Uses authenticated Google Cloud credentials (ADC / Cloud Shell) — no JSON key files.
EXPECTED_PROJECT="styleoai-dev"
ADMIN_EMAIL="${1:-souvikpati22@gmail.com}"
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
BACKEND_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

if [[ ! "$ADMIN_EMAIL" =~ ^[^[:space:]@]+@[^[:space:]@]+\.[^[:space:]@]+$ ]]; then
  echo "Error: Invalid email format." >&2
  exit 1
fi

export GOOGLE_CLOUD_PROJECT="$EXPECTED_PROJECT"
export FIREBASE_PROJECT_ID="$EXPECTED_PROJECT"

if command -v gcloud >/dev/null 2>&1; then
  gcloud config set project "$EXPECTED_PROJECT" --quiet >/dev/null
  echo "Target GCP/Firebase project set to: $EXPECTED_PROJECT"
else
  echo "Using environment project ID: $EXPECTED_PROJECT"
fi

if ! command -v node >/dev/null 2>&1 || ! command -v npm >/dev/null 2>&1; then
  echo "Error: Node.js (>=20) and npm are required." >&2
  exit 1
fi

cd "$BACKEND_DIR"

if [[ ! -d node_modules/firebase-admin || ! -d node_modules/tsx ]]; then
  echo "Installing backend dependencies..."
  if [[ -f package-lock.json ]]; then
    npm ci --no-audit --no-fund
  else
    npm install --no-audit --no-fund
  fi
fi

echo "Provisioning and verifying server-side admin custom claim..."
npx tsx scripts/set-admin-claim.ts --email "$ADMIN_EMAIL" true
