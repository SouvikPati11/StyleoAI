import * as admin from 'firebase-admin';
import { onCall, HttpsError } from 'firebase-functions/v2/https';
import {
  DEFAULT_AUTHORIZED_ADMIN_EMAIL,
  executeInitialAdminProvisioning,
  ProvisionError,
  type BootstrapRecord,
} from './provisionAdminLogic';

if (!admin.apps.length) {
  admin.initializeApp();
}

const REGION = 'asia-south1';
const BOOTSTRAP_DOC_PATH = 'system_bootstrap/initial_admin';
const ENFORCE_APP_CHECK = process.env.ENFORCE_APP_CHECK === 'true';

/**
 * Authorized email is strictly server-side (never read from client request payload).
 */
const AUTHORIZED_ADMIN_EMAIL = (
  process.env.AUTHORIZED_ADMIN_EMAIL || DEFAULT_AUTHORIZED_ADMIN_EMAIL
).trim();

/**
 * One-time, authenticated, idempotent Callable Cloud Function to grant `{ admin: true }`
 * exclusively to the authorized StyleoAI administrator after server-side Firebase Auth verification.
 *
 * Security notes:
 * - Client payload (`request.data`) is completely ignored.
 * - Cannot grant admin to any other user or revoke admin access.
 * - Requires verified Firebase Auth ID token + canonical `UserRecord` check + one-time Firestore lock.
 * - Never exposes credentials, secrets, or service-account keys.
 */
export const provisionInitialAdmin = onCall(
  {
    region: REGION,
    enforceAppCheck: ENFORCE_APP_CHECK,
    maxInstances: 3,
    timeoutSeconds: 30,
  },
  async (request) => {
    const db = admin.firestore();
    const authAdmin = admin.auth();
    const bootstrapRef = db.doc(BOOTSTRAP_DOC_PATH);

    try {
      const authCtx = request.auth
        ? {
            uid: request.auth.uid,
            tokenEmailVerified: request.auth.token.email_verified === true,
            tokenEmail:
              typeof request.auth.token.email === 'string'
                ? request.auth.token.email
                : undefined,
          }
        : null;

      return await executeInitialAdminProvisioning(authCtx, AUTHORIZED_ADMIN_EMAIL, {
        getAuthUser: async (uid) => {
          const rec = await authAdmin.getUser(uid);
          return {
            uid: rec.uid,
            email: rec.email,
            emailVerified: rec.emailVerified,
            disabled: rec.disabled,
            customClaims: rec.customClaims as Record<string, unknown> | undefined,
          };
        },
        setAdminCustomClaim: async (uid, claims) => {
          await authAdmin.setCustomUserClaims(uid, claims);
        },
        readBootstrapRecord: async (): Promise<BootstrapRecord | null> => {
          const snap = await bootstrapRef.get();
          if (!snap.exists) return null;
          const data = snap.data() ?? {};
          return {
            uid: typeof data.uid === 'string' ? data.uid : '',
            method: typeof data.method === 'string' ? data.method : '',
            provisioned: data.provisioned === true,
          };
        },
        commitProvisioning: async ({ uid, auditLogId, previousClaimAdmin }) => {
          return await db.runTransaction(async (tx) => {
            const snap = await tx.get(bootstrapRef);
            if (snap.exists && snap.data()?.provisioned === true) {
              const existingUid = snap.data()?.uid;
              if (existingUid !== uid) {
                return 'locked_other_uid' as const;
              }
              // Ensure Firestore role remains in sync if previously claimed
              tx.set(
                db.doc(`users/${uid}`),
                {
                  role: 'ADMIN',
                  updatedAt: admin.firestore.FieldValue.serverTimestamp(),
                },
                { merge: true }
              );
              return 'already_same_uid' as const;
            }

            tx.set(bootstrapRef, {
              provisioned: true,
              uid,
              method: 'cloud_function_callable',
              provisionedAt: admin.firestore.FieldValue.serverTimestamp(),
            });

            tx.set(
              db.doc(`users/${uid}`),
              {
                role: 'ADMIN',
                updatedAt: admin.firestore.FieldValue.serverTimestamp(),
              },
              { merge: true }
            );

            tx.set(db.doc(`admin_activity_logs/${auditLogId}`), {
              adminUid: 'cloud_function_bootstrap',
              action: 'GRANT_ADMIN_CLAIM',
              targetCollection: 'users',
              targetId: uid,
              previousValue: String(previousClaimAdmin),
              newValue: 'true',
              timestamp: admin.firestore.FieldValue.serverTimestamp(),
            });

            return 'committed' as const;
          });
        },
      });
    } catch (err: unknown) {
      if (err instanceof ProvisionError) {
        throw new HttpsError(err.code, err.message);
      }
      if (err instanceof HttpsError) {
        throw err;
      }
      const code = (err as { code?: string })?.code ?? 'unknown';
      console.error('[provisionInitialAdmin] unexpected failure:', code);
      throw new HttpsError('internal', 'Initial admin provisioning failed. Please try again.');
    }
  }
);
