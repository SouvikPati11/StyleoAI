import * as admin from 'firebase-admin';

/**
 * DEPRECATED for initial provisioning — use the `provisionInitialAdmin` Firebase Cloud Function
 * in `firebase/functions/src/index.ts` instead (zero manual terminal commands required).
 * Retained solely as an emergency break-glass CLI for revoking/recovering claims using
 * keyless Application Default Credentials — never commit keys:
 *   export GOOGLE_CLOUD_PROJECT=styleoai-dev
 *   npx tsx scripts/set-admin-claim.ts --email <EMAIL> <true|false>
 */
async function main() {
  const args = process.argv.slice(2);
  let targetUid: string | undefined;
  let flag: string | undefined;
  let lookupEmail: string | undefined;

  if (args[0] === '--email') {
    lookupEmail = args[1]?.trim();
    flag = args[2];
    if (!lookupEmail || (flag !== 'true' && flag !== 'false')) {
      console.error('Usage: npx tsx scripts/set-admin-claim.ts --email <EMAIL> <true|false>');
      process.exit(1);
    }
  } else {
    targetUid = args[0]?.trim();
    flag = args[1];
    if (!targetUid || (flag !== 'true' && flag !== 'false')) {
      console.error('Usage: npx tsx scripts/set-admin-claim.ts <FIREBASE_UID> <true|false>');
      console.error('   or: npx tsx scripts/set-admin-claim.ts --email <EMAIL> <true|false>');
      process.exit(1);
    }
  }

  const projectId =
    process.env.FIREBASE_PROJECT_ID ||
    process.env.GOOGLE_CLOUD_PROJECT ||
    process.env.GCLOUD_PROJECT ||
    undefined;

  if (!admin.apps.length) {
    admin.initializeApp(projectId ? { projectId } : undefined);
  }

  if (lookupEmail) {
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(lookupEmail)) {
      console.error('Invalid email format provided to --email.');
      process.exit(1);
    }
    let userRecord: admin.auth.UserRecord;
    try {
      userRecord = await admin.auth().getUserByEmail(lookupEmail);
    } catch (err: unknown) {
      const code = (err as { code?: string })?.code;
      if (code === 'auth/user-not-found') {
        console.error(
          `No Firebase Authentication user found for that email in project "${projectId || 'default'}". ` +
            'Sign into the StyleoAI app once with Google Sign-In first, then re-run this script.'
        );
        process.exit(1);
      }
      throw err;
    }
    targetUid = userRecord.uid;
    console.log(`Verified Firebase Auth user exists (UID: ${targetUid}, emailVerified: ${userRecord.emailVerified})`);
  } else {
    const existing = await admin.auth().getUser(targetUid!);
    console.log(`Verified Firebase Auth user exists (UID: ${existing.uid}, emailVerified: ${existing.emailVerified})`);
  }

  const uid = targetUid!;
  const isAdmin = flag === 'true';

  // Assign ONLY the server-side Firebase Custom Claim `admin`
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

  // Read-back verification against Firebase Authentication
  const verified = await admin.auth().getUser(uid);
  const claims = verified.customClaims || {};
  const claimKeys = Object.keys(claims);
  if (claims.admin !== isAdmin || claimKeys.some((k) => k !== 'admin')) {
    console.error(
      `Verification failed: expected customClaims={"admin":${isAdmin}}, got keys=${JSON.stringify(claimKeys)}.`
    );
    process.exit(1);
  }

  console.log(
    JSON.stringify({
      status: 'verified',
      projectId: projectId || 'default',
      uid: verified.uid,
      emailVerified: verified.emailVerified,
      customClaims: { admin: claims.admin },
      firestoreRoleSynced: isAdmin ? 'ADMIN' : 'USER',
    })
  );
  console.log('Done. Sign out and sign back in on the app to refresh the Firebase ID token.');
}

main().catch((err: unknown) => {
  const safeErr = err as { code?: string; message?: string };
  console.error('Failed to set admin custom claim:', safeErr.code || '', safeErr.message || 'Unknown error');
  process.exit(1);
});
