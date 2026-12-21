import { Request, Response, NextFunction } from 'express';
import * as admin from 'firebase-admin';
import { appCheckAdmin, authAdmin, CONFIG, db } from '../config';

export interface AuthedRequest extends Request {
  user?: admin.auth.DecodedIdToken;
  rawBody?: Buffer;
}

/**
 * Verifies Firebase App Check (when enabled), Firebase ID Token, and account active status.
 */
export async function requireAuth(req: AuthedRequest, res: Response, next: NextFunction) {
  if (CONFIG.enforceAppCheck) {
    const appCheckToken = req.header('X-Firebase-AppCheck');
    if (!appCheckToken) {
      return res.status(401).json({ error: 'Missing Firebase App Check token.' });
    }
    try {
      await appCheckAdmin.verifyToken(appCheckToken);
    } catch {
      return res.status(401).json({ error: 'Invalid Firebase App Check token.' });
    }
  }

  const header = req.header('Authorization') || '';
  if (!header.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'Missing Authorization Bearer token.' });
  }

  try {
    const decoded = await authAdmin.verifyIdToken(header.slice(7), true);
    const userSnap = await db.doc(`users/${decoded.uid}`).get();
    if (userSnap.exists && userSnap.data()?.active === false) {
      return res.status(403).json({ error: 'Account is suspended. Please contact support.' });
    }
    req.user = decoded;
    return next();
  } catch {
    return res.status(401).json({ error: 'Invalid, revoked, or expired auth token.' });
  }
}

/**
 * Enforces server-issued Firebase Custom Claim `admin === true`.
 * Never trusts phone numbers, emails, or client-submitted role fields.
 */
export function requireAdmin(req: AuthedRequest, res: Response, next: NextFunction) {
  if (req.user?.admin !== true) {
    return res.status(403).json({ error: 'Admin authorization required.' });
  }
  return next();
}

const rateBuckets = new Map<string, number[]>();

export function rateLimitPerUser(maxRequests: number, windowMs: number) {
  return (req: AuthedRequest, res: Response, next: NextFunction) => {
    const key = req.user?.uid || req.ip || 'anonymous';
    const now = Date.now();
    const recent = (rateBuckets.get(key) || []).filter((ts) => now - ts < windowMs);
    if (recent.length >= maxRequests) {
      return res.status(429).json({ error: 'Rate limit exceeded. Please wait before retrying.' });
    }
    recent.push(now);
    rateBuckets.set(key, recent);
    return next();
  };
}
