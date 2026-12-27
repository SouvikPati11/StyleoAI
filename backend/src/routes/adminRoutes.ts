import { Router, Response } from 'express';
import crypto from 'crypto';
import { z } from 'zod';
import { authAdmin, db, serverTimestamp } from '../config';
import { AuthedRequest, requireAdmin, requireAuth } from '../middleware/auth';
import { refundRazorpayPayment } from '../services/razorpayService';

export const adminRouter = Router();

// Every route under /api/v1/admin enforces Firebase ID Token + Admin Custom Claim
adminRouter.use(requireAuth, requireAdmin);

async function logAudit(adminUid: string, action: string, targetCollection: string, targetId: string, previousValue: string, newValue: string) {
  await db.doc(`admin_activity_logs/${crypto.randomUUID()}`).set({
    adminUid,
    action,
    targetCollection,
    targetId,
    previousValue,
    newValue,
    timestamp: serverTimestamp(),
  });
}

// 1. Dashboard & Reports Overview (computed from real Firestore docs)
adminRouter.get('/reports/summary', async (req: AuthedRequest, res: Response) => {
  const days = Math.min(365, Math.max(1, Number(req.query.days || 30)));
  const cutoff = new Date(Date.now() - days * 86_400_000);

  const [usersSnap, jobsSnap, subsSnap, paymentsSnap, refundsSnap] = await Promise.all([
    db.collection('users').get(),
    db.collection('generation_jobs').where('createdAt', '>=', cutoff).get(),
    db.collection('subscriptions').get(),
    db.collection('payments').where('timestamp', '>=', cutoff).get(),
    db.collection('refunds').where('timestamp', '>=', cutoff).get(),
  ]);

  const jobs = jobsSnap.docs.map((d) => d.data());
  const payments = paymentsSnap.docs.map((d) => d.data());
  const refunds = refundsSnap.docs.map((d) => d.data());
  const subs = subsSnap.docs.map((d) => d.data());

  const successPayments = payments.filter((p) => p.status === 'SUCCESS' || p.status === 'REFUNDED');
  const grossRevenueInr = successPayments.reduce((s, p) => s + Number(p.amountInr || 0), 0);
  const refundTotalInr = refunds.reduce((s, r) => s + Number(r.amountInr || 0), 0);
  const feesInr = successPayments.reduce((s, p) => s + Number(p.feeInr || 0), 0);
  const estimatedAiCostInr = jobs.reduce((s, j) => s + Number(j.estimatedApiCostInr || 0), 0);

  return res.json({
    rangeDays: days,
    totalUsers: usersSnap.size,
    totalGenerations: jobs.length,
    successfulGenerations: jobs.filter((j) => j.status === 'COMPLETED').length,
    failedGenerations: jobs.filter((j) => j.status === 'FAILED').length,
    pendingGenerations: jobs.filter((j) => j.status === 'QUEUED' || j.status === 'PROCESSING').length,
    activeSubscriptions: subs.filter((s) => s.status === 'ACTIVE').length,
    activeTrials: subs.filter((s) => s.status === 'TRIALING').length,
    grossRevenueInr,
    refundTotalInr,
    feesInr,
    netRevenueInr: Math.max(0, grossRevenueInr - refundTotalInr - feesInr),
    estimatedAiCostInr,
  });
});

// 2. Users Management
adminRouter.get('/users', async (_req: AuthedRequest, res: Response) => {
  const snap = await db.collection('users').orderBy('createdAt', 'desc').limit(200).get();
  return res.json({ users: snap.docs.map((d) => ({ uid: d.id, ...d.data() })) });
});

adminRouter.patch('/users/:uid/block', async (req: AuthedRequest, res: Response) => {
  const schema = z.object({ blocked: z.boolean() });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  const targetUid = String(req.params.uid);
  if (targetUid === req.user!.uid) {
    return res.status(400).json({ error: 'Cannot suspend your own admin account.' });
  }
  await db.doc(`users/${targetUid}`).set({ active: !parsed.data.blocked, updatedAt: serverTimestamp() }, { merge: true });
  await authAdmin.updateUser(targetUid, { disabled: parsed.data.blocked });
  if (parsed.data.blocked) {
    await authAdmin.revokeRefreshTokens(targetUid);
  }
  await logAudit(req.user!.uid, parsed.data.blocked ? 'BLOCK_USER' : 'UNBLOCK_USER', 'users', targetUid, `active=${parsed.data.blocked}`, `active=${!parsed.data.blocked}`);
  return res.json({ ok: true });
});

adminRouter.post('/credits/adjust', async (req: AuthedRequest, res: Response) => {
  const schema = z.object({
    userId: z.string().min(3),
    delta: z.number().int().refine((v) => v !== 0 && Math.abs(v) <= 50000),
    reason: z.string().min(3).max(200),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  const { userId, delta, reason } = parsed.data;
  const walletRef = db.doc(`user_wallets/${userId}`);
  const result = await db.runTransaction(async (tx) => {
    const snap = await tx.get(walletRef);
    const w = snap.data() || { paidCredits: 0, bonusCredits: 0, trialCredits: 0, reservedCredits: 0 };
    const prev = Number(w.paidCredits || 0) + Number(w.bonusCredits || 0) + Number(w.trialCredits || 0);
    const nextBonus = Math.max(0, Number(w.bonusCredits || 0) + delta);
    const nextTotal = Number(w.paidCredits || 0) + nextBonus + Number(w.trialCredits || 0);
    tx.set(walletRef, { ...w, bonusCredits: nextBonus, updatedAt: serverTimestamp() }, { merge: true });
    tx.set(db.doc(`credit_transactions/${crypto.randomUUID()}`), {
      userId,
      type: 'ADMIN_ADJUST',
      amount: nextTotal - prev,
      previousBalance: prev,
      newBalance: nextTotal,
      referenceId: req.user!.uid,
      note: reason,
      status: 'COMPLETED',
      timestamp: serverTimestamp(),
    });
    return { prev, nextTotal };
  });

  await logAudit(req.user!.uid, 'ADJUST_CREDITS', 'user_wallets', userId, String(result.prev), String(result.nextTotal));
  return res.json({ ok: true, ...result });
});

// 3. Dynamic Templates CRUD + Version History
const templateSchema = z.object({
  id: z.string().optional(),
  name: z.string().min(2).max(80),
  description: z.string().max(400).default(''),
  category: z.string().min(2).max(40).default('Cyberpunk'),
  previewImageUri: z.string().min(1),
  referenceImageUri: z.string().nullable().optional(),
  generationType: z.enum(['TEXT_TO_IMAGE', 'IMAGE_TO_IMAGE', 'BOTH']).default('BOTH'),
  prompt: z.string().min(5).max(2000),
  negativePrompt: z.string().max(800).default(''),
  modelId: z.string().min(2).default('model_studio_fast'),
  creditCost: z.number().int().min(1).max(500),
  aspectRatio: z.string().min(3).max(10).default('3:4'),
  resolution: z.string().min(2).max(10).default('2K'),
  trending: z.boolean().default(false),
  status: z.enum(['DRAFT', 'PUBLISHED', 'UNPUBLISHED', 'ARCHIVED', 'HIDDEN']).default('DRAFT'),
  sortOrder: z.number().int().min(0).max(10000).default(100),
});

// 3b. Template Category Management CRUD (Admin-only via requireAuth + requireAdmin)
function slugifyCategory(name: string): string {
  return name.trim().toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '') || 'category';
}

const categorySchema = z.object({
  name: z.string().trim().min(2).max(40),
  description: z.string().trim().max(200).default(''),
  sortOrder: z.number().int().min(0).max(9999).default(10),
  active: z.boolean().default(true),
});

adminRouter.get('/categories', async (_req: AuthedRequest, res: Response) => {
  const [catsSnap, tplSnap] = await Promise.all([
    db.collection('categories').orderBy('sortOrder', 'asc').limit(200).get(),
    db.collection('templates').select('category').get(),
  ]);
  const counts = new Map<string, number>();
  tplSnap.docs.forEach((d) => {
    const key = String(d.data().category || '').trim().toLowerCase();
    if (key) counts.set(key, (counts.get(key) || 0) + 1);
  });
  const categories = catsSnap.docs.map((d) => {
    const data = d.data();
    const key = String(data.name || '').trim().toLowerCase();
    return { id: d.id, ...data, templateCount: counts.get(key) || 0 };
  });
  return res.json({ categories });
});

adminRouter.post('/categories', async (req: AuthedRequest, res: Response) => {
  const parsed = categorySchema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: 'Invalid category payload.' });
  const slug = slugifyCategory(parsed.data.name);
  const dup = await db.collection('categories').where('slug', '==', slug).limit(1).get();
  if (!dup.empty) {
    return res.status(409).json({ error: `A category named "${parsed.data.name}" already exists.` });
  }
  const id = `cat_${slug.replace(/-/g, '_')}_${crypto.randomBytes(2).toString('hex')}`;
  const doc = {
    id,
    name: parsed.data.name,
    slug,
    description: parsed.data.description,
    sortOrder: parsed.data.sortOrder,
    active: parsed.data.active,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  await db.doc(`categories/${id}`).set(doc);
  await logAudit(req.user!.uid, 'CREATE_CATEGORY', 'categories', id, 'none', `${parsed.data.name} (active=${parsed.data.active})`);
  return res.status(201).json({ ok: true, id, category: { ...doc, templateCount: 0 } });
});

adminRouter.put('/categories/:id', async (req: AuthedRequest, res: Response) => {
  const parsed = categorySchema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: 'Invalid category payload.' });
  const id = String(req.params.id);
  const ref = db.doc(`categories/${id}`);
  const existing = await ref.get();
  if (!existing.exists) return res.status(404).json({ error: 'Category not found.' });
  const prevName = String(existing.data()?.name || '');
  const slug = slugifyCategory(parsed.data.name);
  const dup = await db.collection('categories').where('slug', '==', slug).limit(2).get();
  if (dup.docs.some((d) => d.id !== id)) {
    return res.status(409).json({ error: `Another category already uses "${parsed.data.name}".` });
  }

  const batch = db.batch();
  batch.set(
    ref,
    {
      name: parsed.data.name,
      slug,
      description: parsed.data.description,
      sortOrder: parsed.data.sortOrder,
      active: parsed.data.active,
      updatedAt: serverTimestamp(),
    },
    { merge: true }
  );
  if (prevName && prevName !== parsed.data.name) {
    const affected = await db.collection('templates').where('category', '==', prevName).get();
    affected.docs.forEach((doc) => {
      batch.update(doc.ref, { category: parsed.data.name, updatedAt: serverTimestamp() });
    });
  }
  await batch.commit();
  await logAudit(req.user!.uid, 'UPDATE_CATEGORY', 'categories', id, prevName, `${parsed.data.name} (active=${parsed.data.active})`);
  return res.json({
    ok: true,
    id,
    category: { id, name: parsed.data.name, slug, description: parsed.data.description, sortOrder: parsed.data.sortOrder, active: parsed.data.active },
  });
});

adminRouter.delete('/categories/:id', async (req: AuthedRequest, res: Response) => {
  const id = String(req.params.id);
  const reassignToId = typeof req.query.reassignToCategoryId === 'string' ? req.query.reassignToCategoryId.trim() : '';
  const ref = db.doc(`categories/${id}`);
  const snap = await ref.get();
  if (!snap.exists) return res.status(404).json({ error: 'Category not found.' });
  const catName = String(snap.data()?.name || '');

  const affected = await db.collection('templates').where('category', '==', catName).get();
  if (affected.size > 0 && !reassignToId) {
    return res.status(409).json({
      error: `Cannot delete "${catName}" because ${affected.size} template(s) are assigned. Provide reassignToCategoryId to move them safely.`,
    });
  }

  let targetName = '';
  if (reassignToId) {
    if (reassignToId === id) {
      return res.status(400).json({ error: 'Cannot reassign templates to the category being deleted.' });
    }
    const targetSnap = await db.doc(`categories/${reassignToId}`).get();
    if (!targetSnap.exists) return res.status(404).json({ error: 'Reassignment target category not found.' });
    targetName = String(targetSnap.data()?.name || '');
  }

  const batch = db.batch();
  if (affected.size > 0 && targetName) {
    affected.docs.forEach((doc) => {
      batch.update(doc.ref, { category: targetName, updatedAt: serverTimestamp() });
    });
  }
  batch.delete(ref);
  await batch.commit();
  await logAudit(
    req.user!.uid,
    'DELETE_CATEGORY',
    'categories',
    id,
    `${catName} (${affected.size} templates)`,
    targetName ? `DELETED -> reassigned to ${targetName}` : 'DELETED'
  );
  return res.json({ ok: true, reassignedCount: affected.size });
});

adminRouter.get('/templates', async (_req: AuthedRequest, res: Response) => {
  const snap = await db.collection('templates').orderBy('sortOrder', 'asc').limit(300).get();
  return res.json({ templates: snap.docs.map((d) => ({ id: d.id, ...d.data() })) });
});

adminRouter.get('/templates/:id/versions', async (req: AuthedRequest, res: Response) => {
  const id = String(req.params.id);
  const snap = await db.collection('template_versions').where('templateId', '==', id).get();
  const versions = snap.docs
    .map((d) => ({ id: d.id, ...d.data() }))
    .sort((a: Record<string, unknown>, b: Record<string, unknown>) => Number(b.version || 0) - Number(a.version || 0));
  return res.json({ versions });
});

adminRouter.post('/templates', async (req: AuthedRequest, res: Response) => {
  const parsed = templateSchema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  const data = parsed.data;
  const id = data.id || `tpl_${crypto.randomBytes(5).toString('hex')}`;
  const ref = db.doc(`templates/${id}`);
  const saved = await db.runTransaction(async (tx) => {
    const prev = await tx.get(ref);
    const nextVersion = Number(prev.data()?.version || 0) + 1;
    const payload = {
      ...data,
      id,
      version: nextVersion,
      usageCount: Number(prev.data()?.usageCount || 0),
      updatedAt: serverTimestamp(),
      ...(prev.exists ? {} : { createdAt: serverTimestamp() }),
    };
    tx.set(ref, payload, { merge: true });
    tx.set(db.doc(`template_versions/${id}_v${nextVersion}`), {
      templateId: id,
      version: nextVersion,
      prompt: data.prompt,
      negativePrompt: data.negativePrompt,
      modelId: data.modelId,
      creditCost: data.creditCost,
      aspectRatio: data.aspectRatio,
      resolution: data.resolution,
      savedBy: req.user!.uid,
      savedAt: serverTimestamp(),
    });
    return { id, version: nextVersion, previous: prev.data()?.status || 'none' };
  });

  await logAudit(req.user!.uid, data.id ? 'UPDATE_TEMPLATE' : 'CREATE_TEMPLATE', 'templates', id, saved.previous, `v${saved.version} ${data.status}`);
  return res.json({ ok: true, id: saved.id, version: saved.version });
});

adminRouter.delete('/templates/:id', async (req: AuthedRequest, res: Response) => {
  const id = String(req.params.id);
  await db.doc(`templates/${id}`).delete();
  await logAudit(req.user!.uid, 'DELETE_TEMPLATE', 'templates', id, 'exists', 'DELETED');
  return res.json({ ok: true });
});

// 4. AI Model Management
adminRouter.put('/models/:id', async (req: AuthedRequest, res: Response) => {
  const schema = z.object({
    providerModelId: z.string().min(3).max(100).optional(),
    enabled: z.boolean(),
    defaultForT2i: z.boolean(),
    defaultForI2i: z.boolean(),
    creditCost: z.number().int().min(1).max(200),
    estimatedCostPerGenInr: z.number().min(0.05).max(500),
    fallbackModelId: z.string().nullable().optional(),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  const id = String(req.params.id);
  await db.doc(`ai_models/${id}`).set({ ...parsed.data, updatedAt: serverTimestamp() }, { merge: true });
  await logAudit(req.user!.uid, 'UPDATE_MODEL', 'ai_models', id, 'config', JSON.stringify(parsed.data));
  return res.json({ ok: true });
});

// 5. Generations Monitor & Job Refund
adminRouter.get('/generations', async (_req: AuthedRequest, res: Response) => {
  const snap = await db.collection('generation_jobs').orderBy('createdAt', 'desc').limit(150).get();
  return res.json({ jobs: snap.docs.map((d) => ({ id: d.id, ...d.data() })) });
});

adminRouter.post('/generations/:id/refund', async (req: AuthedRequest, res: Response) => {
  const jobId = String(req.params.id);
  const jobRef = db.doc(`generation_jobs/${jobId}`);
  const outcome = await db.runTransaction(async (tx) => {
    const snap = await tx.get(jobRef);
    if (!snap.exists) throw new Error('JOB_NOT_FOUND');
    const job = snap.data()!;
    if (job.refunded === true) throw new Error('ALREADY_REFUNDED');
    const walletRef = db.doc(`user_wallets/${job.userId}`);
    const wSnap = await tx.get(walletRef);
    const w = wSnap.data() || { paidCredits: 0, bonusCredits: 0, trialCredits: 0, reservedCredits: 0 };
    const prev = Number(w.paidCredits || 0) + Number(w.bonusCredits || 0) + Number(w.trialCredits || 0);
    const cost = Number(job.creditCost || 0);
    tx.update(jobRef, { refunded: true, refundedAt: serverTimestamp() });
    tx.set(walletRef, { ...w, bonusCredits: Number(w.bonusCredits || 0) + cost, updatedAt: serverTimestamp() }, { merge: true });
    tx.set(db.doc(`credit_transactions/${crypto.randomUUID()}`), {
      userId: job.userId,
      type: 'REFUND',
      amount: cost,
      previousBalance: prev,
      newBalance: prev + cost,
      referenceId: jobId,
      note: 'Admin refund for generation job',
      status: 'COMPLETED',
      timestamp: serverTimestamp(),
    });
    return cost;
  });

  await logAudit(req.user!.uid, 'REFUND_JOB_CREDITS', 'generation_jobs', jobId, 'active', `refunded=${outcome}`);
  return res.json({ ok: true, refundedCredits: outcome });
});

// 6. Plans, Subscriptions, Payments & Refunds
adminRouter.put('/plans/:id', async (req: AuthedRequest, res: Response) => {
  const schema = z.object({
    name: z.string().min(2).max(80),
    priceInr: z.number().min(1),
    billingFrequency: z.enum(['Monthly', 'Yearly']),
    razorpayPlanId: z.string().optional(),
    trialDurationDays: z.number().int().min(0).max(30),
    trialCredits: z.number().int().min(0).max(5000),
    monthlyCredits: z.number().int().min(1).max(50000),
    authAmountInr: z.number().min(0).max(100),
    autoPayEnabled: z.boolean(),
    available: z.boolean(),
    features: z.string().max(1000),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  const id = String(req.params.id);
  await db.doc(`subscription_plans/${id}`).set({ id, ...parsed.data, updatedAt: serverTimestamp() }, { merge: true });
  await logAudit(req.user!.uid, 'UPDATE_PLAN', 'subscription_plans', id, 'config', `₹${parsed.data.priceInr}/${parsed.data.billingFrequency}`);
  return res.json({ ok: true });
});

adminRouter.get('/subscriptions', async (_req: AuthedRequest, res: Response) => {
  const snap = await db.collection('subscriptions').orderBy('startedAt', 'desc').limit(150).get();
  return res.json({ subscriptions: snap.docs.map((d) => ({ id: d.id, ...d.data() })) });
});

adminRouter.get('/payments', async (_req: AuthedRequest, res: Response) => {
  const snap = await db.collection('payments').orderBy('timestamp', 'desc').limit(150).get();
  return res.json({ payments: snap.docs.map((d) => ({ id: d.id, ...d.data() })) });
});

adminRouter.get('/refunds', async (_req: AuthedRequest, res: Response) => {
  const snap = await db.collection('refunds').orderBy('timestamp', 'desc').limit(150).get();
  return res.json({ refunds: snap.docs.map((d) => ({ id: d.id, ...d.data() })) });
});

adminRouter.post('/payments/:id/refund', async (req: AuthedRequest, res: Response) => {
  const schema = z.object({ reason: z.string().min(3).max(200) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  const paymentId = String(req.params.id);
  const paySnap = await db.doc(`payments/${paymentId}`).get();
  if (!paySnap.exists) return res.status(404).json({ error: 'Payment not found.' });
  const pay = paySnap.data()!;
  if (pay.status === 'REFUNDED') return res.status(409).json({ error: 'Payment already refunded.' });
  if (!pay.providerPaymentId) return res.status(400).json({ error: 'Missing Razorpay payment ID for live refund.' });

  const refundResp = await refundRazorpayPayment(pay.providerPaymentId, Number(pay.amountInr) * 100, {
    reason: parsed.data.reason,
    adminUid: req.user!.uid,
  });

  await db.doc(`payments/${paymentId}`).update({ status: 'REFUNDED', updatedAt: serverTimestamp() });
  await db.doc(`refunds/${refundResp.id}`).set({
    paymentId,
    userId: pay.userId,
    amountInr: pay.amountInr,
    reason: parsed.data.reason,
    status: refundResp.status,
    processedBy: req.user!.uid,
    timestamp: serverTimestamp(),
  });
  await logAudit(req.user!.uid, 'REFUND_PAYMENT', 'payments', paymentId, pay.status, `REFUNDED (${refundResp.id})`);
  return res.json({ ok: true, refundId: refundResp.id });
});

// 7. Settings, Broadcast Notifications & Immutable Audit Logs
adminRouter.put('/settings', async (req: AuthedRequest, res: Response) => {
  const schema = z.object({
    maintenanceMode: z.boolean(),
    allowUserModelSelection: z.boolean(),
    freeTrialEnabled: z.boolean(),
    defaultTrialPlanId: z.string().min(1),
    rateLimitPerMinute: z.number().int().min(1).max(200),
    announcementBanner: z.string().max(300),
    supportEmail: z.string().email(),
    minimumAppVersion: z.string().min(1).max(20),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  await db.doc('app_settings/global').set({ ...parsed.data, updatedAt: serverTimestamp() }, { merge: true });
  await logAudit(req.user!.uid, 'UPDATE_SETTINGS', 'app_settings', 'global', 'settings', `maintenance=${parsed.data.maintenanceMode}`);
  return res.json({ ok: true });
});

adminRouter.post('/notifications/broadcast', async (req: AuthedRequest, res: Response) => {
  const schema = z.object({ title: z.string().min(2).max(100), body: z.string().min(2).max(500) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  await db.doc(`notifications/${crypto.randomUUID()}`).set({
    userId: null,
    title: parsed.data.title,
    body: parsed.data.body,
    category: 'ANNOUNCEMENT',
    read: false,
    timestamp: serverTimestamp(),
  });
  await logAudit(req.user!.uid, 'BROADCAST_NOTIFICATION', 'notifications', 'all', 'none', parsed.data.title);
  return res.json({ ok: true });
});

adminRouter.get('/audit-logs', async (_req: AuthedRequest, res: Response) => {
  const snap = await db.collection('admin_activity_logs').orderBy('timestamp', 'desc').limit(200).get();
  return res.json({ logs: snap.docs.map((d) => ({ id: d.id, ...d.data() })) });
});
