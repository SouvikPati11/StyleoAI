import crypto from 'node:crypto';

export type ProvisionErrorCode =
  | 'unauthenticated'
  | 'permission-denied'
  | 'failed-precondition'
  | 'internal';

export class ProvisionError extends Error {
  public readonly code: ProvisionErrorCode;

  constructor(code: ProvisionErrorCode, message: string) {
    super(message);
    this.name = 'ProvisionError';
    this.code = code;
  }
}

export interface AuthContext {
  uid: string;
  tokenEmailVerified?: boolean;
  tokenEmail?: string;
}

export interface CanonicalAuthUser {
  uid: string;
  email?: string;
  emailVerified: boolean;
  disabled?: boolean;
  customClaims?: Record<string, unknown>;
}

export interface BootstrapRecord {
  uid: string;
  method: string;
  provisioned: boolean;
}

export interface ProvisionDeps {
  getAuthUser(uid: string): Promise<CanonicalAuthUser>;
  setAdminCustomClaim(uid: string, claims: { admin: true }): Promise<void>;
  readBootstrapRecord(): Promise<BootstrapRecord | null>;
  commitProvisioning(params: {
    uid: string;
    auditLogId: string;
    previousClaimAdmin: boolean;
  }): Promise<'committed' | 'already_same_uid' | 'locked_other_uid'>;
}

export interface ProvisionResult {
  status: 'provisioned' | 'already_provisioned';
  admin: true;
  uid: string;
  alreadyProvisioned: boolean;
}

export const DEFAULT_AUTHORIZED_ADMIN_EMAIL = 'souvikpati22@gmail.com';

function normalizeEmail(value: string | undefined): string {
  return (value ?? '').trim().toLowerCase();
}

function timingSafeStringEqual(a: string, b: string): boolean {
  const hashA = crypto.createHash('sha256').update(a, 'utf8').digest();
  const hashB = crypto.createHash('sha256').update(b, 'utf8').digest();
  return crypto.timingSafeEqual(hashA, hashB);
}

/**
 * Pure, server-side one-time initial administrator provisioning logic.
 * Security invariants:
 * - Never reads or accepts email, uid, role, or revoke flags from client payloads.
 * - Requires a valid Firebase Auth identity (`auth.uid`) and verified email.
 * - Fetches the canonical Auth UserRecord server-side and checks exact email match.
 * - Enforces one-time bootstrap lock so no second account can ever escalate.
 * - Idempotent when invoked again by the same already-provisioned admin UID.
 * - Verifies the written custom claim via read-back before recording success.
 */
export async function executeInitialAdminProvisioning(
  auth: AuthContext | null | undefined,
  authorizedEmailRaw: string,
  deps: ProvisionDeps
): Promise<ProvisionResult> {
  if (!auth || !auth.uid || !auth.uid.trim()) {
    throw new ProvisionError('unauthenticated', 'Authentication required.');
  }

  const authorizedEmail = normalizeEmail(authorizedEmailRaw);
  if (!authorizedEmail || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(authorizedEmail)) {
    throw new ProvisionError('internal', 'Server authorized admin email is misconfigured.');
  }

  if (auth.tokenEmailVerified !== true) {
    throw new ProvisionError(
      'permission-denied',
      'A verified Google/Firebase email address is required.'
    );
  }

  const uid = auth.uid.trim();
  const userRecord = await deps.getAuthUser(uid);

  if (!userRecord || userRecord.uid !== uid) {
    throw new ProvisionError('unauthenticated', 'Authenticated user record not found.');
  }

  if (userRecord.disabled === true) {
    throw new ProvisionError('permission-denied', 'Account is disabled.');
  }

  if (userRecord.emailVerified !== true) {
    throw new ProvisionError(
      'permission-denied',
      'Account email is not verified in Firebase Authentication.'
    );
  }

  const canonicalEmail = normalizeEmail(userRecord.email);
  if (!canonicalEmail || !timingSafeStringEqual(canonicalEmail, authorizedEmail)) {
    throw new ProvisionError(
      'permission-denied',
      'This account is not authorized for initial administrator provisioning.'
    );
  }

  // Also ensure token email (if present) agrees with canonical Auth email
  if (auth.tokenEmail && !timingSafeStringEqual(normalizeEmail(auth.tokenEmail), canonicalEmail)) {
    throw new ProvisionError(
      'permission-denied',
      'Authentication token email mismatch. Please sign out and sign in again.'
    );
  }

  // Check one-time bootstrap lock before making any Auth mutation
  const existingBootstrap = await deps.readBootstrapRecord();
  const previousClaimAdmin = userRecord.customClaims?.admin === true;
  if (existingBootstrap?.provisioned) {
    if (existingBootstrap.uid !== uid) {
      throw new ProvisionError(
        'failed-precondition',
        'Initial administrator provisioning has already been completed for another account.'
      );
    }
    if (previousClaimAdmin) {
      return {
        status: 'already_provisioned',
        admin: true,
        uid,
        alreadyProvisioned: true,
      };
    }
  }

  // Only ever assign { admin: true } — never grant extra claims or accept revocations here
  await deps.setAdminCustomClaim(uid, { admin: true });

  // Read-back verification against Firebase Authentication before updating Firestore
  const verified = await deps.getAuthUser(uid);
  const claims = verified.customClaims ?? {};
  const claimKeys = Object.keys(claims);
  if (claims.admin !== true || claimKeys.some((k) => k !== 'admin')) {
    throw new ProvisionError(
      'internal',
      'Server-side custom claim verification failed.'
    );
  }

  const auditLogId = `bootstrap_initial_admin_${uid.slice(0, 12)}`;
  const outcome = await deps.commitProvisioning({
    uid,
    auditLogId,
    previousClaimAdmin,
  });

  if (outcome === 'locked_other_uid') {
    throw new ProvisionError(
      'failed-precondition',
      'Initial administrator provisioning was concurrently completed for another account.'
    );
  }

  return {
    status: outcome === 'already_same_uid' ? 'already_provisioned' : 'provisioned',
    admin: true,
    uid,
    alreadyProvisioned: outcome === 'already_same_uid',
  };
}
