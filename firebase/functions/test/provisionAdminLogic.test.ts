import test from 'node:test';
import assert from 'node:assert/strict';
import {
  DEFAULT_AUTHORIZED_ADMIN_EMAIL,
  executeInitialAdminProvisioning,
  ProvisionError,
  type BootstrapRecord,
  type CanonicalAuthUser,
  type ProvisionDeps,
} from '../src/provisionAdminLogic.ts';

function createHarness(initialUsers: CanonicalAuthUser[], initialBootstrap: BootstrapRecord | null = null) {
  const users = new Map<string, CanonicalAuthUser>(
    initialUsers.map((u) => [u.uid, { ...u, customClaims: u.customClaims ? { ...u.customClaims } : undefined }])
  );
  let bootstrap: BootstrapRecord | null = initialBootstrap ? { ...initialBootstrap } : null;
  let setClaimCalls = 0;
  let lastClaimsWritten: Record<string, unknown> | null = null;
  let auditLogsWritten = 0;
  let simulateReadBackDrop = false;
  let simulateConcurrentOtherUid = false;

  const deps: ProvisionDeps = {
    async getAuthUser(uid) {
      const u = users.get(uid);
      if (!u) throw new Error('auth/user-not-found');
      return {
        ...u,
        customClaims: u.customClaims ? { ...u.customClaims } : undefined,
      };
    },
    async setAdminCustomClaim(uid, claims) {
      setClaimCalls += 1;
      lastClaimsWritten = { ...claims };
      const u = users.get(uid);
      if (!u) throw new Error('auth/user-not-found');
      if (!simulateReadBackDrop) {
        u.customClaims = { ...claims };
      }
    },
    async readBootstrapRecord() {
      return bootstrap ? { ...bootstrap } : null;
    },
    async commitProvisioning({ uid }) {
      if (simulateConcurrentOtherUid) {
        bootstrap = { uid: 'concurrent_other_uid', method: 'cloud_function_callable', provisioned: true };
        return 'locked_other_uid';
      }
      if (bootstrap?.provisioned) {
        return bootstrap.uid === uid ? 'already_same_uid' : 'locked_other_uid';
      }
      bootstrap = { uid, method: 'cloud_function_callable', provisioned: true };
      auditLogsWritten += 1;
      return 'committed';
    },
  };

  return {
    deps,
    users,
    getState: () => ({ bootstrap, setClaimCalls, lastClaimsWritten, auditLogsWritten }),
    setSimulateReadBackDrop: (v: boolean) => {
      simulateReadBackDrop = v;
    },
    setSimulateConcurrentOtherUid: (v: boolean) => {
      simulateConcurrentOtherUid = v;
    },
  };
}

test('rejects unauthenticated caller with unauthenticated error', async () => {
  const h = createHarness([]);
  await assert.rejects(
    () => executeInitialAdminProvisioning(null, DEFAULT_AUTHORIZED_ADMIN_EMAIL, h.deps),
    (err: unknown) => err instanceof ProvisionError && err.code === 'unauthenticated'
  );
  assert.equal(h.getState().setClaimCalls, 0);
  assert.equal(h.getState().auditLogsWritten, 0);
});

test('rejects caller whose ID token email_verified is false', async () => {
  const h = createHarness([
    { uid: 'uid_admin', email: 'souvikpati22@gmail.com', emailVerified: true },
  ]);
  await assert.rejects(
    () =>
      executeInitialAdminProvisioning(
        { uid: 'uid_admin', tokenEmailVerified: false, tokenEmail: 'souvikpati22@gmail.com' },
        DEFAULT_AUTHORIZED_ADMIN_EMAIL,
        h.deps
      ),
    (err: unknown) => err instanceof ProvisionError && err.code === 'permission-denied'
  );
  assert.equal(h.getState().setClaimCalls, 0);
});

test('rejects unauthorized email even if verified and ignores client context', async () => {
  const h = createHarness([
    { uid: 'uid_user', email: 'someoneelse@example.com', emailVerified: true },
  ]);
  await assert.rejects(
    () =>
      executeInitialAdminProvisioning(
        { uid: 'uid_user', tokenEmailVerified: true, tokenEmail: 'someoneelse@example.com' },
        DEFAULT_AUTHORIZED_ADMIN_EMAIL,
        h.deps
      ),
    (err: unknown) => err instanceof ProvisionError && err.code === 'permission-denied'
  );
  assert.equal(h.getState().setClaimCalls, 0);
  assert.equal(h.getState().auditLogsWritten, 0);
  assert.equal(h.getState().bootstrap, null);
});

test('rejects spoofed tokenEmail when canonical Auth user email differs', async () => {
  const h = createHarness([
    { uid: 'uid_attacker', email: 'attacker@example.com', emailVerified: true },
  ]);
  await assert.rejects(
    () =>
      executeInitialAdminProvisioning(
        { uid: 'uid_attacker', tokenEmailVerified: true, tokenEmail: 'souvikpati22@gmail.com' },
        DEFAULT_AUTHORIZED_ADMIN_EMAIL,
        h.deps
      ),
    (err: unknown) => err instanceof ProvisionError && err.code === 'permission-denied'
  );
  assert.equal(h.getState().setClaimCalls, 0);
});

test('rejects disabled authorized user', async () => {
  const h = createHarness([
    { uid: 'uid_admin', email: 'souvikpati22@gmail.com', emailVerified: true, disabled: true },
  ]);
  await assert.rejects(
    () =>
      executeInitialAdminProvisioning(
        { uid: 'uid_admin', tokenEmailVerified: true, tokenEmail: 'souvikpati22@gmail.com' },
        DEFAULT_AUTHORIZED_ADMIN_EMAIL,
        h.deps
      ),
    (err: unknown) => err instanceof ProvisionError && err.code === 'permission-denied'
  );
  assert.equal(h.getState().setClaimCalls, 0);
});

test('rejects authorized email when canonical Auth emailVerified is false', async () => {
  const h = createHarness([
    { uid: 'uid_admin', email: 'souvikpati22@gmail.com', emailVerified: false },
  ]);
  await assert.rejects(
    () =>
      executeInitialAdminProvisioning(
        { uid: 'uid_admin', tokenEmailVerified: true, tokenEmail: 'souvikpati22@gmail.com' },
        DEFAULT_AUTHORIZED_ADMIN_EMAIL,
        h.deps
      ),
    (err: unknown) => err instanceof ProvisionError && err.code === 'permission-denied'
  );
  assert.equal(h.getState().setClaimCalls, 0);
});

test('provisions only { admin: true } for verified authorized email and writes audit log + bootstrap lock', async () => {
  const h = createHarness([
    { uid: 'uid_admin', email: 'SouvikPati22@gmail.com', emailVerified: true },
  ]);
  const res = await executeInitialAdminProvisioning(
    { uid: 'uid_admin', tokenEmailVerified: true, tokenEmail: 'souvikpati22@gmail.com' },
    DEFAULT_AUTHORIZED_ADMIN_EMAIL,
    h.deps
  );

  assert.deepEqual(res, {
    status: 'provisioned',
    admin: true,
    uid: 'uid_admin',
    alreadyProvisioned: false,
  });
  assert.equal(h.getState().setClaimCalls, 1);
  assert.deepEqual(h.getState().lastClaimsWritten, { admin: true });
  assert.deepEqual(h.users.get('uid_admin')?.customClaims, { admin: true });
  assert.equal(h.getState().auditLogsWritten, 1);
  assert.deepEqual(h.getState().bootstrap, {
    uid: 'uid_admin',
    method: 'cloud_function_callable',
    provisioned: true,
  });
});

test('idempotent repeat call by same verified admin returns already_provisioned without duplicate claim or audit writes', async () => {
  const h = createHarness(
    [{ uid: 'uid_admin', email: 'souvikpati22@gmail.com', emailVerified: true, customClaims: { admin: true } }],
    { uid: 'uid_admin', method: 'cloud_function_callable', provisioned: true }
  );
  const res = await executeInitialAdminProvisioning(
    { uid: 'uid_admin', tokenEmailVerified: true, tokenEmail: 'souvikpati22@gmail.com' },
    DEFAULT_AUTHORIZED_ADMIN_EMAIL,
    h.deps
  );

  assert.deepEqual(res, {
    status: 'already_provisioned',
    admin: true,
    uid: 'uid_admin',
    alreadyProvisioned: true,
  });
  assert.equal(h.getState().setClaimCalls, 0);
  assert.equal(h.getState().auditLogsWritten, 0);
});

test('refuses provisioning when bootstrap lock already belongs to another UID', async () => {
  const h = createHarness(
    [{ uid: 'uid_new_admin', email: 'souvikpati22@gmail.com', emailVerified: true }],
    { uid: 'uid_original_admin', method: 'cloud_function_callable', provisioned: true }
  );
  await assert.rejects(
    () =>
      executeInitialAdminProvisioning(
        { uid: 'uid_new_admin', tokenEmailVerified: true, tokenEmail: 'souvikpati22@gmail.com' },
        DEFAULT_AUTHORIZED_ADMIN_EMAIL,
        h.deps
      ),
    (err: unknown) => err instanceof ProvisionError && err.code === 'failed-precondition'
  );
  assert.equal(h.getState().setClaimCalls, 0);
  assert.equal(h.getState().auditLogsWritten, 0);
});

test('fails closed with internal error if read-back custom claim verification fails', async () => {
  const h = createHarness([
    { uid: 'uid_admin', email: 'souvikpati22@gmail.com', emailVerified: true },
  ]);
  h.setSimulateReadBackDrop(true);

  await assert.rejects(
    () =>
      executeInitialAdminProvisioning(
        { uid: 'uid_admin', tokenEmailVerified: true, tokenEmail: 'souvikpati22@gmail.com' },
        DEFAULT_AUTHORIZED_ADMIN_EMAIL,
        h.deps
      ),
    (err: unknown) => err instanceof ProvisionError && err.code === 'internal'
  );
  assert.equal(h.getState().auditLogsWritten, 0);
  assert.equal(h.getState().bootstrap, null);
});

test('handles concurrent lock loss cleanly with failed-precondition', async () => {
  const h = createHarness([
    { uid: 'uid_admin', email: 'souvikpati22@gmail.com', emailVerified: true },
  ]);
  h.setSimulateConcurrentOtherUid(true);

  await assert.rejects(
    () =>
      executeInitialAdminProvisioning(
        { uid: 'uid_admin', tokenEmailVerified: true, tokenEmail: 'souvikpati22@gmail.com' },
        DEFAULT_AUTHORIZED_ADMIN_EMAIL,
        h.deps
      ),
    (err: unknown) => err instanceof ProvisionError && err.code === 'failed-precondition'
  );
  assert.equal(h.getState().auditLogsWritten, 0);
});

test('rejects invalid server-side authorized email configuration', async () => {
  const h = createHarness([
    { uid: 'uid_admin', email: 'souvikpati22@gmail.com', emailVerified: true },
  ]);
  await assert.rejects(
    () =>
      executeInitialAdminProvisioning(
        { uid: 'uid_admin', tokenEmailVerified: true, tokenEmail: 'souvikpati22@gmail.com' },
        'not-an-email',
        h.deps
      ),
    (err: unknown) => err instanceof ProvisionError && err.code === 'internal'
  );
  assert.equal(h.getState().setClaimCalls, 0);
});
