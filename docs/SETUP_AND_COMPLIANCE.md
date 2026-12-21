# StyleoAI — Production Architecture, Migration & Compliance Guide

## 1. Android Package & Namespace Migration
- **Previous identity:** `namespace = "com.example"`, `applicationId = "com.aistudio.styleoai.kvxrmq"`
- **New identity:** `namespace = "com.styleoai.app"`, `applicationId = "com.styleoai.app"`
- All Kotlin source, unit test, and instrumented test files were moved to `com/styleoai/app/`.
- **Play Store Notice:** `com.styleoai.app` is a brand-new Android application identity. It cannot update an existing Google Play Store listing published under a different `applicationId` in place; create a new Play Console listing if needed.

## 2. Debug vs Release Build Isolation
- **Debug (`BuildConfig.ENABLE_SANDBOX_MODE = true`):**
  - When `app/google-services.json` and `STYLEO_API_BASE_URL` are absent, allows local Room/DataStore UI testing and preview workflows.
  - As soon as both Firebase and the HTTPS backend URL are attached, `StyleoViewModel` automatically switches to `ProductionAiRepository`.
- **Release (`BuildConfig.ENABLE_SANDBOX_MODE = false`, `IS_PRODUCTION_BUILD = true`):**
  - Disables seeded Admin (`+91 9000000001`), any-6-digit OTP bypass, `PreviewPlaceholderAiRepository`, fake AutoPay trial activation, fake credit package purchases, and fake refunds.
  - Fails closed with clear error messages if Firebase Phone Auth, backend URL, or billing setup is missing.
  - Uses HTTPS-only network policy (`res/xml/network_security_config.xml`).

## 3. New Firebase Project (Separate Google Account)
See **`firebase/README.md`** for exact step-by-step instructions to create separate `styleoai-dev` and `styleoai-prod` projects under your intended Google Account, register **`com.styleoai.app`**, deploy `firestore.rules` / `firestore.indexes.json` / `storage.rules`, and grant the first Admin Custom Claim.

**Current Debug Keystore Fingerprints** (read-only from `debug.keystore`):
- SHA-1: `65:59:EE:F0:21:FB:15:E3:80:A8:B6:B2:AD:31:C5:88:9B:7A:B8:7C`
- SHA-256: `A0:AD:9F:DF:4F:43:C1:34:EE:09:FC:F3:6C:BF:AC:80:A0:58:00:B1:0A:70:AF:06:87:DF:4F:1D:43:86:6A:A6`

## 4. Cloud Run Backend & Real Gemini AI (`backend/`)
Architecture: `Android App -> Cloud Run Backend (Firebase Auth + App Check + Atomic Credits) -> @google/genai -> Firebase Storage -> Android App`

Verified Gemini Nano Banana image generation/editing model IDs configured as defaults (editable from Admin Panel):
- Standard: `gemini-nano-banana-2.1`
- Pro: `gemini-3-pro-image`
- Lite / Economy: `gemini-3.1-flash-lite-image`

Required secrets in **Google Secret Manager** (never committed or placed in the APK):
- `GEMINI_API_KEY` (paid billing project required for image generation models)
- `RAZORPAY_KEY_ID`
- `RAZORPAY_KEY_SECRET`
- `RAZORPAY_WEBHOOK_SECRET`
- `TASKS_WORKER_SECRET` (optional Cloud Tasks queue protection)

Deploy example (run in your new GCP project):
```bash
cd backend
npm install && npm run build
gcloud run deploy styleoai-backend \
  --source . \
  --region asia-south1 \
  --set-env-vars "NODE_ENV=production,ENFORCE_APP_CHECK=true,FIREBASE_PROJECT_ID=<NEW_PROJECT_ID>,FIREBASE_STORAGE_BUCKET=<NEW_PROJECT_ID>.firebasestorage.app" \
  --set-secrets "GEMINI_API_KEY=GEMINI_API_KEY:latest,RAZORPAY_KEY_ID=RAZORPAY_KEY_ID:latest,RAZORPAY_KEY_SECRET=RAZORPAY_KEY_SECRET:latest,RAZORPAY_WEBHOOK_SECRET=RAZORPAY_WEBHOOK_SECRET:latest"
```
Set the resulting HTTPS URL via `STYLEO_API_BASE_URL` in GitHub Secrets / Gradle properties (`-PstyleoApiBaseUrl=https://...`).

## 5. Razorpay & Google Play Store Payments Policy (India)
- Configure Razorpay webhook URL: `https://<cloud-run-url>/api/v1/webhooks/razorpay`
  - Events: `subscription.authenticated`, `subscription.charged`, `subscription.cancelled`, `subscription.halted`, `payment.failed`, `refund.processed`.
  - Free Trial credits activate **only** after cryptographic mandate verification (`verifySubscriptionSignature` or signed webhook).
- **Google Play Billing Compliance (India):**
  - Digital credits and subscriptions distributed via Google Play in India may offer Razorpay alongside Google Play Billing **only** after enrolling in **Google Play User Choice Billing / Alternative Billing**, integrating Google's Alternative Billing APIs, displaying the mandatory user-choice disclosure screen, reporting every alternative transaction within 24 hours, and maintaining PCI-DSS/support compliance.
  - For non-India Play Store regions (or if not enrolled), digital purchases must use **Google Play Billing Library**.
  - Media selection uses the zero-permission Android Photo Picker (`ActivityResultContracts.PickVisualMedia`).

## 6. Release AAB & GitHub Secrets
Required GitHub Repository Secrets for `.github/workflows/android-build.yml`:
- `GOOGLE_SERVICES_JSON_BASE64` — base64-encoded `app/google-services.json` from your new prod Firebase project
- `STYLEO_API_BASE_URL` — HTTPS Cloud Run backend endpoint
- `UPLOAD_KEYSTORE_BASE64` — base64-encoded release upload keystore (keep offline backup)
- `STORE_PASSWORD` & `KEY_PASSWORD` — keystore credentials
