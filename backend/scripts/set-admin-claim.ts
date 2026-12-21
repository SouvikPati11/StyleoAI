import * as admin from 'firebase-admin';

/**
 * Trusted server-side CLI to grant or revoke Admin Custom Claims on a Firebase user.
 * Run OUTSIDE the Android client with Application Default Credentials:
 *   export GOOGLE_APPLICATION_CREDENTIALS=/secure/path/outside-repo/sa.json
 *   npx tsx scripts/set-admin-claim.ts <FIREBASE_UID> true
 */
async function main() {
  const [uid, flag] = process.argv.slice(2);
  if (!uid || (flag !== 'true' && flag !== 'false')) {
    console.error('Usage: npx tsx scripts/set-admin-claim.ts <FIREBASE_UID> <true|false>');
    process.exit(1);
  }

  if (!admin.apps.length) {
    admin.initializeApp();
  }

  const isAdmin = flag === 'true';
  await admin.auth().setCustomUserClaims(uid, { admin: isAdmin });

  const db = admin.firestore();
  await db.doc(`users/${uid}`).set(
    {
      role: isAdmin ? 'ADMIN' : 'USER',
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  await db.doc(`admin_activity_logs/${Date.now()}_${uid.slice(0, 6)}`).set({
    adminUid: 'cli_bootstrap',
    action: isAdmin ? 'GRANT_ADMIN_CLAIM' : 'REVOKE_ADMIN_CLAIM',
    targetCollection: 'users',
    targetId: uid,
    previousValue: String(!isAdmin),
    newValue: String(isAdmin),
    timestamp: admin.firestore.FieldValue.serverTimestamp(),
  });

  console.log(`Successfully set admin=${isAdmin} custom claim for UID: ${uid}`);
}

main().catch((err) => {
  console.error('Failed to set admin custom claim:', err);
  process.exit(1);
});
