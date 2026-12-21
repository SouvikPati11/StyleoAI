#!/usr/bin/env bash
set -euo pipefail

# Strict project guard — deploys ONLY to styleoai-dev
EXPECTED_PROJECT="styleoai-dev"

cd "$(dirname "$0")"
echo "Verifying Firebase CLI authentication and target project ($EXPECTED_PROJECT)..."
firebase deploy \
  --project "$EXPECTED_PROJECT" \
  --only firestore:rules,firestore:indexes,storage
