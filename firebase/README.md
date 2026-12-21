# StyleoAI — New Firebase Project Setup (Different Google Account)

> **Important:** AI Studio's built-in Firebase provisioning tool binds to the connected AI Studio Google Account and cannot switch accounts or provision Firebase Storage, Phone Auth, FCM, or Cloud Run. Follow the steps below in your **intended separate Google Account**.

## 1. Create New Dev & Prod Firebase Projects
1. Open [Firebase Console](https://console.firebase.google.com/) signed in **only** to your intended Google Account.
2. Create two projects for isolation:
   - `styleoai-dev` (testing & staging)
   - `styleoai-prod` (production Play Store release)
3. Enable the **Blaze (Pay-as-you-go)** billing plan (required for Phone Auth SMS beyond test numbers, Cloud Storage, Cloud Run, Secret Manager, and Gemini API billing).

## 2. Register the Android App (`com.styleoai.app`)
1. Add an Android app with exact package name: **`com.styleoai.app`**
2. Add your SHA-1 and SHA-256 certificate fingerprints:
   - **Current Debug Keystore Fingerprints** (extracted read-only from `debug.keystore`):
     - SHA-1: `65:59:EE:F0:21:FB:15:E3:80:A8:B6:B2:AD:31:C5:88:9B:7A:B8:7C`
     - SHA-256: `A0:AD:9F:DF:4F:43:C1:34:EE:09:FC:F3:6C:BF:AC:80:A0:58:00:B1:0A:70:AF:06:87:DF:4F:1D:43:86:6A:A6`
   - **Release Upload Keystore & Play App Signing Fingerprints**:
     - Run `keytool -list -v -keystore my-upload-key.jks -alias upload`
     - Also copy SHA-1/SHA-256 from **Google Play Console -> Setup -> App integrity -> App signing key certificate**.
3. Download `google-services.json` and place it at: **`app/google-services.json`** (gitignored for production; supply via GitHub Secret `GOOGLE_SERVICES_JSON_BASE64` in CI).

## 3. Enable Required Firebase Services
- **Authentication -> Sign-in method -> Phone**: Enable Phone Auth. Configure SMS region policy (e.g., India `+91`, US `+1`, etc.) and add test phone numbers **only** in the `dev` project.
- **Firestore Database**: Create database in `asia-south1` (Mumbai) for low latency in India (production mode).
- **Firebase Storage**: Create default bucket in `asia-south1`.
- **Firebase App Check**: Register `com.styleoai.app` with **Play Integrity** (release) and **Debug Provider** (dev). Enable Enforcement for Firestore, Storage, and Auth once tested.
- **Firebase Cloud Messaging (FCM)**: Enabled automatically with the Firebase project; link APNs/server keys only if needed.

## 4. Deploy Rules & Indexes
```bash
cd firebase
cp .firebaserc.example .firebaserc   # fill in your NEW project IDs
firebase login                        # log in with your NEW Google Account
firebase use prod                     # or dev
firebase deploy --only firestore:rules,firestore:indexes,storage
```

## 5. Grant First Admin Custom Claim (Server-Side Only)
Never hardcode admin phone numbers in the Android APK. After signing into your new project with your admin mobile number, run the trusted backend script using Application Default Credentials (never commit service-account JSONs!):
```bash
cd backend
export GOOGLE_APPLICATION_CREDENTIALS=/secure/path/outside-repo/sa.json
npx tsx scripts/set-admin-claim.ts <ADMIN_FIREBASE_UID> true
```
Sign out and sign back in on the app so the ID token refreshes with `admin: true`.
