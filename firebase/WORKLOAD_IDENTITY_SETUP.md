# One-Time Google Cloud Workload Identity Federation Setup (`styleoai-dev`)

This guide configures **keyless** GitHub Actions deployment for `.github/workflows/deploy-firebase-admin.yml` — **no `FIREBASE_TOKEN` and no service-account JSON private keys**.

> Replace `<PROJECT_NUMBER>` with your numeric GCP project number for `styleoai-dev` and `<GITHUB_OWNER>/<REPO_NAME>` with your GitHub repository (e.g., `souvikpati22/styleoai`).

## 1. Enable Required Google Cloud APIs
In **Google Cloud Console → APIs & Services → Library** (project `styleoai-dev`), make sure these APIs are **Enabled**:
- IAM Credentials API (`iamcredentials.googleapis.com`)
- Security Token Service API (`sts.googleapis.com`)
- Cloud Functions API (`cloudfunctions.googleapis.com`)
- Cloud Build API (`cloudbuild.googleapis.com`)
- Artifact Registry API (`artifactregistry.googleapis.com`)
- Cloud Run Admin API (`run.googleapis.com`)
- Eventarc API (`eventarc.googleapis.com`)
- Firebase Rules API (`firebaserules.googleapis.com`)
- Cloud Firestore API (`firestore.googleapis.com`)
- Identity Toolkit / Firebase Auth API (`identitytoolkit.googleapis.com`)

## 2. Create a Dedicated Deploy Service Account (No Keys!)
In **IAM & Admin → Service Accounts → Create service account**:
- Name: `github-firebase-deployer`
- Email: `github-firebase-deployer@styleoai-dev.iam.gserviceaccount.com`
- Do **NOT** create or download any JSON key for it.

Grant these **least-privilege** roles to `github-firebase-deployer@styleoai-dev.iam.gserviceaccount.com`:
- `roles/cloudfunctions.developer` (deploy `provisionInitialAdmin`)
- `roles/firebaserules.admin` (deploy `firestore.rules`)
- `roles/iam.serviceAccountUser` (attach runtime service account during Gen 2 deploy)
- `roles/artifactregistry.writer` (store built function container image)
- `roles/cloudbuild.builds.editor` (build Gen 2 function)
- `roles/run.admin` (update Gen 2 Cloud Run service backing `provisionInitialAdmin`)
- `roles/firebase.viewer` (inspect project / verify `functions:list`)

Also ensure the **runtime** service account used by `provisionInitialAdmin` (default: `<PROJECT_NUMBER>-compute@developer.gserviceaccount.com` or a dedicated runtime SA) has:
- `roles/firebaseauth.admin` (read canonical user & set `{ "admin": true }` custom claim)
- `roles/datastore.user` (write `users/{uid}.role`, `system_bootstrap/initial_admin`, and `admin_activity_logs`)

## 3. Create Workload Identity Pool & GitHub OIDC Provider
In **IAM & Admin → Workload Identity Federation → Create Pool**:
- Pool name: `github-actions-pool`
- Provider name: `github-oidc`
- Provider type: **OpenID Connect (OIDC)**
- Issuer URL: `https://token.actions.githubusercontent.com`
- Attribute mapping:
  - `google.subject` = `assertion.sub`
  - `attribute.repository` = `assertion.repository`
- Attribute condition (restricts to **only** your repository):
  - `assertion.repository == "<GITHUB_OWNER>/<REPO_NAME>"`

Then grant the pool principal permission to impersonate `github-firebase-deployer`:
- Principal:
  `principalSet://iam.googleapis.com/projects/<PROJECT_NUMBER>/locations/global/workloadIdentityPools/github-actions-pool/attribute.repository/<GITHUB_OWNER>/<REPO_NAME>`
- Role: `roles/iam.workloadIdentityUser`

## 4. Add Two Non-Key GitHub Repository Secrets
In **GitHub → Your Repo → Settings → Secrets and variables → Actions → New repository secret**:
1. **`GCP_WORKLOAD_IDENTITY_PROVIDER`**
   ```text
   projects/<PROJECT_NUMBER>/locations/global/workloadIdentityPools/github-actions-pool/providers/github-oidc
   ```
2. **`GCP_DEPLOY_SERVICE_ACCOUNT`**
   ```text
   github-firebase-deployer@styleoai-dev.iam.gserviceaccount.com
   ```

## 5. Run Deployment From Your Phone (No Terminal)
1. Open your GitHub repo on your phone browser (or the GitHub mobile app).
2. Tap **Actions** → **StyleoAI Deploy Admin Function & Rules (styleoai-dev)**.
3. Tap **Run workflow**.
4. Enter `styleoai-dev` in **confirm_project**, keep **deploy_target** as `both`, and tap **Run workflow**.
5. Wait for the green checkmark and open the run summary to confirm `provisionInitialAdmin` is `ACTIVE` in `asia-south1`.
