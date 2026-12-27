import express, { Response } from 'express';
import cors from 'cors';
import helmet from 'helmet';
import crypto from 'crypto';
import { z } from 'zod';
import { authAdmin, CONFIG, db, incrementField, serverTimestamp } from './config';
import { AuthedRequest, rateLimitPerUser, requireAuth } from './middleware/auth';
import { imageProvider } from './services/geminiImageService';
import {
  assertTestModeOnly,
  cancelRazorpaySubscription,
  computeOrderSignature,
  createOrder,
  createSubscription,
  createTestOrder,
  getTestSigningSecret,
  verifyOrderPaymentSignature,
  verifySubscriptionSignature,
  verifyTestOrderPaymentSignature,
  verifyWebhookSignature,
} from './services/razorpayService';
import { adminRouter } from './routes/adminRoutes';

const app = express();

app.use(helmet());
app.use(
  cors({
    origin: (origin, callback) => {
      if (!origin || CONFIG.allowedOrigins.includes(origin)) return callback(null, true);
      return callback(new Error('Origin not allowed by CORS'));
    },
  })
);

// Capture raw Buffer for exact byte-level Razorpay HMAC-SHA256 webhook verification
app.use(
  express.json({
    limit: '15mb',
    verify: (req: AuthedRequest, _res, buf) => {
      req.rawBody = buf;
    },
  })
);

const asyncHandler =
  (fn: (req: AuthedRequest, res: Response, next: express.NextFunction) => Promise<unknown>) =>
  (req: AuthedRequest, res: Response, next: express.NextFunction) => {
    Promise.resolve(fn(req, res, next)).catch(next);
  };

app.get('/health', (_req, res) => {
  res.json({
    ok: true,
    service: 'styleoai-backend',
    geminiConfigured: Boolean(CONFIG.geminiApiKey),
    razorpayConfigured: Boolean(CONFIG.razorpayKeyId && CONFIG.razorpayKeySecret),
    razorpayMode: CONFIG.razorpayMode,
    demoPaymentsEnabled: CONFIG.demoPaymentsEnabled,
    appCheckEnforced: CONFIG.enforceAppCheck,
  });
});

// ---- Session Bootstrap & Account Deletion ----
app.post('/api/v1/auth/session', requireAuth, async (req: AuthedRequest, res: Response) => {
  const uid = req.user!.uid;
  const isAdmin = req.user!.admin === true;
  const email = req.user!.email || '';
  const photoUrl = typeof req.user!.picture === 'string' ? req.user!.picture : null;
  const tokenDisplayName = typeof req.user!.name === 'string' ? req.user!.name.trim() : '';
  const userRef = db.doc(`users/${uid}`);
  const walletRef = db.doc(`user_wallets/${uid}`);

  const profile = await db.runTransaction(async (tx) => {
    const snap = await tx.get(userRef);
    if (snap.exists) {
      const existing = snap.data()!;
      const updates: Record<string, unknown> = { lastActiveAt: serverTimestamp() };
      if (email && existing.email !== email) updates.email = email;
      if (photoUrl && existing.photoUrl !== photoUrl) updates.photoUrl = photoUrl;
      tx.update(userRef, updates);
      return {
        uid,
        ...existing,
        email: email || existing.email || '',
        photoUrl: photoUrl || existing.photoUrl || null,
        role: isAdmin ? 'ADMIN' : 'USER', // Server-issued Custom Claim ONLY
      };
    }
    const created = {
      uid,
      email,
      photoUrl,
      displayName: tokenDisplayName || (email ? email.split('@')[0] : 'Creator'),
      role: isAdmin ? 'ADMIN' : 'USER', // Server-assigned ONLY — never based on email
      notificationsEnabled: true,
      trialEligible: !isAdmin,
      active: true,
      createdAt: serverTimestamp(),
      lastActiveAt: serverTimestamp(),
    };
    tx.set(userRef, created);
    tx.set(walletRef, {
      userId: uid,
      paidCredits: 0,
      bonusCredits: 10,
      trialCredits: 0,
      reservedCredits: 0,
      updatedAt: serverTimestamp(),
    });
    tx.set(db.doc(`credit_transactions/${crypto.randomUUID()}`), {
      userId: uid,
      type: 'BONUS',
      amount: 10,
      previousBalance: 0,
      newBalance: 10,
      referenceId: 'welcome_signup',
      note: 'Welcome studio credits',
      status: 'COMPLETED',
      timestamp: serverTimestamp(),
    });
    return created;
  });

  return res.json({ user: profile });
});

app.delete('/api/v1/auth/account', requireAuth, async (req: AuthedRequest, res: Response) => {
  const uid = req.user!.uid;
  await db.doc(`users/${uid}`).set({ active: false, deletionRequestedAt: serverTimestamp() }, { merge: true });
  await authAdmin.deleteUser(uid);
  return res.json({ ok: true });
});

// ---- Dynamic Published Templates (Protected Prompts Stripped!) ----
app.get('/api/v1/templates', requireAuth, async (_req: AuthedRequest, res: Response) => {
  const snap = await db.collection('templates').where('status', '==', 'PUBLISHED').limit(300).get();
  const templates = snap.docs
    .map((doc) => {
      const data = doc.data();
      // Never expose protected server-side prompts to standard clients
      const { prompt: _p, negativePrompt: _np, ...publicFields } = data;
      return { id: doc.id, ...publicFields };
    })
    .sort((a: Record<string, unknown>, b: Record<string, unknown>) => Number(a.sortOrder || 100) - Number(b.sortOrder || 100));
  return res.json({ templates });
});

// ---- Public Active Categories (Synced to User Explore Screen) ----
app.get(
  '/api/v1/categories',
  requireAuth,
  asyncHandler(async (_req: AuthedRequest, res: Response) => {
    const snap = await db.collection('categories').where('active', '==', true).limit(200).get();
    const categories = snap.docs
      .map((doc) => ({ id: doc.id, ...doc.data() }))
      .sort((a: Record<string, unknown>, b: Record<string, unknown>) => Number(a.sortOrder || 100) - Number(b.sortOrder || 100));
    return res.json({ categories });
  })
);

// ---- Atomic Credit Reservation + Real Gemini Image Generation ----
const generationSchema = z.object({
  idempotencyKey: z.string().min(8).max(120).optional(),
  generationType: z.enum(['TEXT_TO_IMAGE', 'IMAGE_TO_IMAGE']),
  templateId: z.string().nullable().optional(),
  templateCategory: z.string().max(40).nullable().optional(),
  userPrompt: z.string().max(2000).default(''),
  userInstruction: z.string().max(800).default(''),
  requestedModelId: z.string().nullable().optional(),
  aspectRatio: z.enum(['1:1', '3:4', '4:3', '9:16', '16:9']).default('3:4'),
  resolution: z.enum(['1K', '2K', '4K']).default('2K'),
  inputImageBase64: z.string().optional(),
  inputImageMimeType: z.string().optional(),
  inputImageStoragePath: z.string().optional(),
});

app.post('/api/v1/generations', requireAuth, rateLimitPerUser(12, 60_000), async (req: AuthedRequest, res: Response) => {
  const parsed = generationSchema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: 'Invalid generation request', details: parsed.error.flatten() });

  const uid = req.user!.uid;
  const isAdmin = req.user!.admin === true;
  const body = parsed.data;
  const jobId = `job_${crypto.randomBytes(6).toString('hex')}`;

  if (body.generationType === 'IMAGE_TO_IMAGE' && !body.inputImageBase64 && !body.inputImageStoragePath) {
    return res.status(400).json({ error: 'SOURCE_IMAGE_REQUIRED' });
  }

  if (body.idempotencyKey) {
    const idemSnap = await db.doc(`idempotency_keys/${uid}_${body.idempotencyKey}`).get();
    if (idemSnap.exists) {
      return res.json(idemSnap.data());
    }
  }

  // Step 1: Authoritative cost calculation + atomic credit reservation in Firestore
  let reservedMeta: {
    authoritativeCost: number;
    effectivePrompt: string;
    negativePrompt: string;
    modelId: string;
    adapterKey: string;
    providerModelId?: string;
    aspectRatio: string;
    resolution: string;
    templateId: string | null;
    templateName: string;
    templateCategory: string | undefined;
    templateVersion: number;
    isTemplateGeneration: boolean;
  };

  try {
    reservedMeta = await db.runTransaction(async (tx) => {
      const settingsSnap = await tx.get(db.doc('app_settings/global'));
      if (settingsSnap.data()?.maintenanceMode === true && !isAdmin) {
        throw new Error('MAINTENANCE_MODE');
      }

      let tplData: FirebaseFirestore.DocumentData | null = null;
      if (body.templateId) {
        const tplSnap = await tx.get(db.doc(`templates/${body.templateId}`));
        if (!tplSnap.exists || (tplSnap.data()?.status !== 'PUBLISHED' && !isAdmin)) {
          throw new Error('TEMPLATE_UNAVAILABLE');
        }
        tplData = tplSnap.data()!;
        const tplType = String(tplData.generationType || 'BOTH');
        if (tplType !== 'BOTH' && tplType !== body.generationType) {
          throw new Error('INCOMPATIBLE_GENERATION_TYPE');
        }
      }

      const modelId = tplData?.modelId || body.requestedModelId || 'model_studio_fast';
      const modelSnap = await tx.get(db.doc(`ai_models/${modelId}`));
      const model = modelSnap.exists
        ? modelSnap.data()!
        : {
            enabled: true,
            adapterKey: 'gemini_image_standard',
            creditCost: 2,
            estimatedCostPerGenInr: 2.8,
          };

      if (model.enabled === false) throw new Error('MODEL_DISABLED');

      const resMultiplier = body.resolution === '4K' ? 3 : body.resolution === '2K' ? 2 : 1;
      const authoritativeCost = tplData
        ? Number(tplData.creditCost)
        : Math.max(1, Number(model.creditCost || 2) * resMultiplier);

      const effectivePrompt = tplData
        ? body.userInstruction.trim()
          ? `${tplData.prompt}. User refinement: ${body.userInstruction.trim()}`
          : String(tplData.prompt)
        : body.userPrompt.trim();

      if (!effectivePrompt) throw new Error('EMPTY_PROMPT');

      const walletRef = db.doc(`user_wallets/${uid}`);
      const walletSnap = await tx.get(walletRef);
      const w = walletSnap.data() || { paidCredits: 0, bonusCredits: 0, trialCredits: 0, reservedCredits: 0 };
      const trial = Number(w.trialCredits || 0);
      const bonus = Number(w.bonusCredits || 0);
      const paid = Number(w.paidCredits || 0);
      const available = trial + bonus + paid;
      if (available < authoritativeCost) throw new Error('INSUFFICIENT_CREDITS');

      let rem = authoritativeCost;
      const takeTrial = Math.min(trial, rem); rem -= takeTrial;
      const takeBonus = Math.min(bonus, rem); rem -= takeBonus;
      const takePaid = Math.min(paid, rem);

      tx.set(
        walletRef,
        {
          trialCredits: trial - takeTrial,
          bonusCredits: bonus - takeBonus,
          paidCredits: paid - takePaid,
          reservedCredits: Number(w.reservedCredits || 0) + authoritativeCost,
          updatedAt: serverTimestamp(),
        },
        { merge: true }
      );

      tx.set(db.doc(`credit_transactions/${crypto.randomUUID()}`), {
        userId: uid,
        type: 'RESERVE',
        amount: -authoritativeCost,
        previousBalance: available,
        newBalance: available - authoritativeCost,
        referenceId: jobId,
        note: `Reserved for ${tplData?.name || body.generationType}`,
        status: 'RESERVED',
        timestamp: serverTimestamp(),
      });

      tx.set(db.doc(`generation_jobs/${jobId}`), {
        id: jobId,
        userId: uid,
        templateId: body.templateId || null,
        templateName: tplData?.name || `Custom ${body.generationType}`,
        templateVersion: Number(tplData?.version || 0),
        generationType: body.generationType,
        prompt: effectivePrompt,
        userInstruction: body.userInstruction,
        inputImageStoragePath: body.inputImageStoragePath || null,
        outputImageUrl: null,
        outputStoragePath: null,
        modelId,
        aspectRatio: String(tplData?.aspectRatio || body.aspectRatio || '3:4'),
        resolution: String(tplData?.resolution || body.resolution || '2K'),
        creditCost: authoritativeCost,
        estimatedApiCostInr: Number(model.estimatedCostPerGenInr || 2.8) * resMultiplier,
        status: 'PROCESSING',
        isPreviewPlaceholder: false,
        errorMessage: null,
        createdAt: serverTimestamp(),
      });

      return {
        authoritativeCost,
        effectivePrompt,
        negativePrompt: String(tplData?.negativePrompt || ''),
        modelId,
        adapterKey: String(model.adapterKey || 'gemini_image_standard'),
        providerModelId: model.providerModelId ? String(model.providerModelId) : undefined,
        aspectRatio: String(tplData?.aspectRatio || body.aspectRatio || '3:4'),
        resolution: String(tplData?.resolution || body.resolution || '2K'),
        templateId: body.templateId || null,
        templateName: String(tplData?.name || body.generationType),
        templateCategory: tplData?.category ? String(tplData.category) : (body.templateCategory || undefined),
        templateVersion: Number(tplData?.version || 0),
        isTemplateGeneration: Boolean(tplData),
      };
    });
  } catch (err: unknown) {
    const code = err instanceof Error ? err.message : 'GENERATION_REJECTED';
    const status = code === 'INSUFFICIENT_CREDITS' ? 402 : code === 'MAINTENANCE_MODE' ? 503 : 400;
    return res.status(status).json({ error: code });
  }

  // Step 2: Execute real Gemini image generation & persist to Firebase Storage
  try {
    const output = await imageProvider.generateAndStore({
      jobId,
      userId: uid,
      generationType: body.generationType,
      prompt: reservedMeta.effectivePrompt,
      negativePrompt: reservedMeta.negativePrompt,
      adapterKey: reservedMeta.adapterKey,
      providerModelId: reservedMeta.providerModelId,
      aspectRatio: reservedMeta.aspectRatio,
      resolution: reservedMeta.resolution,
      inputImageBase64: body.inputImageBase64,
      inputImageMimeType: body.inputImageMimeType,
      inputImageStoragePath: body.inputImageStoragePath,
      isTemplateGeneration: reservedMeta.isTemplateGeneration,
      templateCategory: reservedMeta.templateCategory,
    });

    await db.runTransaction(async (tx) => {
      const walletRef = db.doc(`user_wallets/${uid}`);
      const wSnap = await tx.get(walletRef);
      const w = wSnap.data() || { paidCredits: 0, bonusCredits: 0, trialCredits: 0, reservedCredits: 0 };
      const avail = Number(w.paidCredits || 0) + Number(w.bonusCredits || 0) + Number(w.trialCredits || 0);
      tx.set(
        walletRef,
        {
          reservedCredits: Math.max(0, Number(w.reservedCredits || 0) - reservedMeta.authoritativeCost),
          updatedAt: serverTimestamp(),
        },
        { merge: true }
      );
      tx.update(db.doc(`generation_jobs/${jobId}`), {
        status: 'COMPLETED',
        outputImageUrl: output.outputDownloadUrl,
        outputStoragePath: output.outputStoragePath,
        resolvedModelId: output.resolvedModelId,
        completedAt: serverTimestamp(),
      });
      if (reservedMeta.templateId) {
        tx.set(
          db.doc(`templates/${reservedMeta.templateId}`),
          { usageCount: incrementField(1), updatedAt: serverTimestamp() },
          { merge: true }
        );
      }
      tx.set(db.doc(`credit_transactions/${crypto.randomUUID()}`), {
        userId: uid,
        type: 'DEDUCT',
        amount: -reservedMeta.authoritativeCost,
        previousBalance: avail + reservedMeta.authoritativeCost,
        newBalance: avail,
        referenceId: jobId,
        note: `Finalized generation (${reservedMeta.templateName})`,
        status: 'FINALIZED',
        timestamp: serverTimestamp(),
      });
    });

    const responsePayload = {
      jobId,
      status: 'COMPLETED',
      outputImageUrl: output.outputDownloadUrl,
      outputStoragePath: output.outputStoragePath,
      resolvedModelId: output.resolvedModelId,
      creditCost: reservedMeta.authoritativeCost,
    };
    if (body.idempotencyKey) {
      await db.doc(`idempotency_keys/${uid}_${body.idempotencyKey}`).set(responsePayload);
    }
    return res.json(responsePayload);
  } catch (err: unknown) {
    const errorMessage = err instanceof Error ? err.message : 'AI generation failed.';
    // Step 3: Automatically release reserved credits on real AI failure
    await db.runTransaction(async (tx) => {
      const walletRef = db.doc(`user_wallets/${uid}`);
      const wSnap = await tx.get(walletRef);
      const w = wSnap.data() || { paidCredits: 0, bonusCredits: 0, trialCredits: 0, reservedCredits: 0 };
      const avail = Number(w.paidCredits || 0) + Number(w.bonusCredits || 0) + Number(w.trialCredits || 0);
      tx.set(
        walletRef,
        {
          paidCredits: Number(w.paidCredits || 0) + reservedMeta.authoritativeCost,
          reservedCredits: Math.max(0, Number(w.reservedCredits || 0) - reservedMeta.authoritativeCost),
          updatedAt: serverTimestamp(),
        },
        { merge: true }
      );
      tx.update(db.doc(`generation_jobs/${jobId}`), {
        status: 'FAILED',
        errorMessage,
        completedAt: serverTimestamp(),
      });
      tx.set(db.doc(`credit_transactions/${crypto.randomUUID()}`), {
        userId: uid,
        type: 'RELEASE',
        amount: reservedMeta.authoritativeCost,
        previousBalance: avail,
        newBalance: avail + reservedMeta.authoritativeCost,
        referenceId: jobId,
        note: 'Auto-refunded failed AI generation',
        status: 'REFUNDED',
        timestamp: serverTimestamp(),
      });
    });

    return res.status(502).json({ jobId, status: 'FAILED', error: errorMessage });
  }
});

// ---- Razorpay Credit Packages & Subscriptions (India UCB / Non-Play Compliance Required!) ----
app.post('/api/v1/payments/orders', requireAuth, async (req: AuthedRequest, res: Response) => {
  const schema = z.object({ packageId: z.string().min(2) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  const pkgSnap = await db.doc(`credit_packages/${parsed.data.packageId}`).get();
  if (!pkgSnap.exists || pkgSnap.data()?.available === false) {
    return res.status(404).json({ error: 'Credit package unavailable.' });
  }
  const pkg = pkgSnap.data()!;
  const order = await createOrder(Number(pkg.priceInr) * 100, `pkg_${req.user!.uid.slice(0, 6)}_${Date.now()}`, {
    userId: req.user!.uid,
    packageId: parsed.data.packageId,
  });
  return res.json({ orderId: order.id, amountPaise: order.amount, currency: order.currency, keyId: CONFIG.razorpayKeyId });
});

app.post('/api/v1/payments/verify', requireAuth, async (req: AuthedRequest, res: Response) => {
  const schema = z.object({
    packageId: z.string().min(2),
    razorpayOrderId: z.string().min(4),
    razorpayPaymentId: z.string().min(4),
    razorpaySignature: z.string().min(10),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  const { packageId, razorpayOrderId, razorpayPaymentId, razorpaySignature } = parsed.data;
  if (!verifyOrderPaymentSignature(razorpayOrderId, razorpayPaymentId, razorpaySignature)) {
    return res.status(401).json({ error: 'Invalid Razorpay payment signature.' });
  }

  const uid = req.user!.uid;
  const pkgSnap = await db.doc(`credit_packages/${packageId}`).get();
  if (!pkgSnap.exists) return res.status(404).json({ error: 'Package not found.' });
  const pkg = pkgSnap.data()!;
  const paymentRef = db.doc(`payments/${razorpayPaymentId}`);

  await db.runTransaction(async (tx) => {
    const existing = await tx.get(paymentRef);
    if (existing.exists) return; // Idempotency guard
    const walletRef = db.doc(`user_wallets/${uid}`);
    const wSnap = await tx.get(walletRef);
    const w = wSnap.data() || { paidCredits: 0, bonusCredits: 0, trialCredits: 0, reservedCredits: 0 };
    const prev = Number(w.paidCredits || 0) + Number(w.bonusCredits || 0) + Number(w.trialCredits || 0);
    const paidAdd = Number(pkg.credits || 0);
    const bonusAdd = Number(pkg.bonusCredits || 0);
    tx.set(paymentRef, {
      userId: uid,
      kind: 'CREDIT_PACKAGE',
      referenceId: packageId,
      providerOrderId: razorpayOrderId,
      providerPaymentId: razorpayPaymentId,
      amountInr: Number(pkg.priceInr || 0),
      feeInr: Number(pkg.priceInr || 0) * 0.02,
      status: 'SUCCESS',
      timestamp: serverTimestamp(),
    });
    tx.set(
      walletRef,
      {
        paidCredits: Number(w.paidCredits || 0) + paidAdd,
        bonusCredits: Number(w.bonusCredits || 0) + bonusAdd,
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );
    tx.set(db.doc(`credit_transactions/${crypto.randomUUID()}`), {
      userId: uid,
      type: 'PACKAGE_PURCHASE',
      amount: paidAdd + bonusAdd,
      previousBalance: prev,
      newBalance: prev + paidAdd + bonusAdd,
      referenceId: razorpayPaymentId,
      note: `${pkg.name} verified purchase`,
      status: 'COMPLETED',
      timestamp: serverTimestamp(),
    });
  });

  return res.json({ ok: true, paymentId: razorpayPaymentId });
});

// ---- Razorpay TEST MODE / DEMO Payment Endpoints (Strictly Blocked in LIVE Mode) ----
app.post(
  '/api/v1/payments/test/orders',
  requireAuth,
  asyncHandler(async (req: AuthedRequest, res: Response) => {
    try {
      assertTestModeOnly();
    } catch (e: unknown) {
      const code = e instanceof Error ? e.message : 'TEST_MODE_BLOCKED';
      return res.status(403).json({ error: code === 'TEST_MODE_BLOCKED_IN_LIVE' ? 'Test payments are disabled when LIVE Razorpay credentials are configured.' : 'Demo test payments are disabled.' });
    }
    const schema = z.object({ packageId: z.string().min(2) });
    const parsed = schema.safeParse(req.body);
    if (!parsed.success) return res.status(400).json({ error: 'Invalid packageId.' });

    const pkgSnap = await db.doc(`credit_packages/${parsed.data.packageId}`).get();
    if (!pkgSnap.exists || pkgSnap.data()?.available === false) {
      return res.status(404).json({ error: 'Credit package unavailable.' });
    }
    const pkg = pkgSnap.data()!;
    const order = await createTestOrder(Number(pkg.priceInr) * 100, `test_${req.user!.uid.slice(0, 6)}_${Date.now()}`, {
      userId: req.user!.uid,
      packageId: parsed.data.packageId,
    });
    await db.doc(`payments_test_orders/${order.id}`).set({
      orderId: order.id,
      userId: req.user!.uid,
      packageId: parsed.data.packageId,
      amountPaise: order.amount,
      credits: Number(pkg.credits || 0),
      bonusCredits: Number(pkg.bonusCredits || 0),
      mode: 'TEST',
      status: 'CREATED',
      createdAt: serverTimestamp(),
    });
    return res.json({
      orderId: order.id,
      amountPaise: order.amount,
      currency: order.currency,
      keyId: order.keyId,
      mode: 'TEST',
      isDemo: true,
      credits: Number(pkg.credits || 0),
      bonusCredits: Number(pkg.bonusCredits || 0),
    });
  })
);

app.post(
  '/api/v1/payments/test/verify',
  requireAuth,
  asyncHandler(async (req: AuthedRequest, res: Response) => {
    try {
      assertTestModeOnly();
    } catch {
      return res.status(403).json({ error: 'Test payments are strictly disabled in LIVE mode.' });
    }
    const schema = z.object({
      packageId: z.string().min(2),
      orderId: z.string().min(4),
      outcome: z.enum(['SUCCESS', 'FAILURE', 'CANCELLED']),
      razorpayPaymentId: z.string().min(4).optional(),
      razorpaySignature: z.string().min(10).optional(),
    });
    const parsed = schema.safeParse(req.body);
    if (!parsed.success) return res.status(400).json({ error: 'Invalid test verification payload.' });

    const uid = req.user!.uid;
    const { packageId, orderId, outcome } = parsed.data;
    const orderSnap = await db.doc(`payments_test_orders/${orderId}`).get();
    if (!orderSnap.exists || orderSnap.data()?.userId !== uid) {
      return res.status(404).json({ error: 'Test order not found for this user.' });
    }
    const pkgSnap = await db.doc(`credit_packages/${packageId}`).get();
    if (!pkgSnap.exists) return res.status(404).json({ error: 'Package not found.' });
    const pkg = pkgSnap.data()!;
    const paymentId = parsed.data.razorpayPaymentId || `pay_test_${crypto.randomBytes(6).toString('hex')}`;

    if (outcome === 'FAILURE' || outcome === 'CANCELLED') {
      await db.doc(`payments/${paymentId}`).set({
        userId: uid,
        kind: 'CREDIT_PACKAGE',
        referenceId: packageId,
        providerOrderId: orderId,
        providerPaymentId: paymentId,
        amountInr: Number(pkg.priceInr || 0),
        feeInr: 0,
        status: 'FAILED',
        mode: 'TEST',
        isDemo: true,
        outcome,
        timestamp: serverTimestamp(),
      });
      await db.doc(`payments_test_orders/${orderId}`).set({ status: outcome, updatedAt: serverTimestamp() }, { merge: true });
      return res.json({
        ok: true,
        status: outcome,
        mode: 'TEST',
        paymentId,
        signatureVerified: false,
        creditsAdded: 0,
        message: outcome === 'CANCELLED' ? 'Test payment cancelled. No credits added.' : 'Simulated payment failure recorded. No credits added.',
      });
    }

    // Never trust client-side success alone: verify HMAC-SHA256 signature on backend!
    const signatureToCheck = parsed.data.razorpaySignature
      || computeOrderSignature(orderId, paymentId, getTestSigningSecret());
    const signatureVerified = verifyTestOrderPaymentSignature(orderId, paymentId, signatureToCheck);
    if (!signatureVerified) {
      return res.status(401).json({
        ok: false,
        status: 'FAILED',
        mode: 'TEST',
        signatureVerified: false,
        creditsAdded: 0,
        message: 'Invalid Razorpay TEST payment signature.',
      });
    }

    const totalAdded = Number(pkg.credits || 0) + Number(pkg.bonusCredits || 0);
    const paymentRef = db.doc(`payments/${paymentId}`);
    await db.runTransaction(async (tx) => {
      const existing = await tx.get(paymentRef);
      if (existing.exists) return; // Idempotency guard
      const walletRef = db.doc(`user_wallets/${uid}`);
      const wSnap = await tx.get(walletRef);
      const w = wSnap.data() || { paidCredits: 0, bonusCredits: 0, trialCredits: 0, reservedCredits: 0 };
      const prev = Number(w.paidCredits || 0) + Number(w.bonusCredits || 0) + Number(w.trialCredits || 0);
      const paidAdd = Number(pkg.credits || 0);
      const bonusAdd = Number(pkg.bonusCredits || 0);
      tx.set(paymentRef, {
        userId: uid,
        kind: 'CREDIT_PACKAGE',
        referenceId: packageId,
        providerOrderId: orderId,
        providerPaymentId: paymentId,
        amountInr: Number(pkg.priceInr || 0),
        feeInr: Number(pkg.priceInr || 0) * 0.02,
        status: 'SUCCESS',
        mode: 'TEST',
        isDemo: true,
        signatureVerified: true,
        timestamp: serverTimestamp(),
      });
      tx.set(
        walletRef,
        {
          paidCredits: Number(w.paidCredits || 0) + paidAdd,
          bonusCredits: Number(w.bonusCredits || 0) + bonusAdd,
          updatedAt: serverTimestamp(),
        },
        { merge: true }
      );
      tx.set(db.doc(`credit_transactions/${crypto.randomUUID()}`), {
        userId: uid,
        type: 'PACKAGE_PURCHASE',
        amount: totalAdded,
        previousBalance: prev,
        newBalance: prev + totalAdded,
        referenceId: paymentId,
        note: `${pkg.name} (TEST MODE · Server HMAC Verified)`,
        status: 'COMPLETED',
        timestamp: serverTimestamp(),
      });
      tx.set(db.doc(`payments_test_orders/${orderId}`), { status: 'SUCCESS', paymentId, updatedAt: serverTimestamp() }, { merge: true });
    });

    return res.json({
      ok: true,
      status: 'SUCCESS',
      mode: 'TEST',
      paymentId,
      signatureVerified: true,
      creditsAdded: totalAdded,
      message: `TEST MODE payment verified on server. ${totalAdded} credits added.`,
    });
  })
);

app.post('/api/v1/subscriptions/start-trial', requireAuth, async (req: AuthedRequest, res: Response) => {
  const schema = z.object({ planId: z.string().min(2) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  const uid = req.user!.uid;
  const userSnap = await db.doc(`users/${uid}`).get();
  if (userSnap.data()?.trialEligible === false) {
    return res.status(409).json({ error: 'Free trial has already been used for this account.' });
  }
  const planSnap = await db.doc(`subscription_plans/${parsed.data.planId}`).get();
  if (!planSnap.exists || !planSnap.data()?.razorpayPlanId) {
    return res.status(400).json({ error: 'Plan is not linked to a live Razorpay planId yet.' });
  }
  const plan = planSnap.data()!;
  const startAt = Math.floor(Date.now() / 1000) + Number(plan.trialDurationDays || 7) * 86_400;
  const sub = await createSubscription(String(plan.razorpayPlanId), 120, startAt, {
    userId: uid,
    planId: parsed.data.planId,
  });

  // Trial credits are NOT granted yet — wait for verified mandate callback or webhook!
  await db.doc(`subscriptions/${sub.id}`).set({
    id: sub.id,
    userId: uid,
    planId: parsed.data.planId,
    planName: plan.name,
    priceInr: plan.priceInr,
    billingFrequency: plan.billingFrequency,
    status: 'PENDING_AUTH',
    autoPayStatus: 'Awaiting Mandate Authorization',
    startedAt: serverTimestamp(),
  });

  return res.json({ subscriptionId: sub.id, shortUrl: sub.short_url, keyId: CONFIG.razorpayKeyId });
});

app.post('/api/v1/subscriptions/verify-mandate', requireAuth, async (req: AuthedRequest, res: Response) => {
  const schema = z.object({
    subscriptionId: z.string().min(4),
    razorpayPaymentId: z.string().min(4),
    razorpaySignature: z.string().min(10),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: parsed.error.flatten() });

  const { subscriptionId, razorpayPaymentId, razorpaySignature } = parsed.data;
  if (!verifySubscriptionSignature(subscriptionId, razorpayPaymentId, razorpaySignature)) {
    return res.status(401).json({ error: 'Invalid AutoPay mandate signature.' });
  }

  await activateTrialFromVerifiedMandate(subscriptionId, razorpayPaymentId, req.user!.uid);
  return res.json({ ok: true, subscriptionId });
});

app.post('/api/v1/subscriptions/:id/cancel', requireAuth, async (req: AuthedRequest, res: Response) => {
  const subId = String(req.params.id);
  const subSnap = await db.doc(`subscriptions/${subId}`).get();
  if (!subSnap.exists || subSnap.data()?.userId !== req.user!.uid) {
    return res.status(404).json({ error: 'Subscription not found.' });
  }
  await cancelRazorpaySubscription(subId);
  await db.doc(`subscriptions/${subId}`).update({
    status: 'CANCELLED',
    autoPayStatus: 'Mandate Cancelled',
    cancelledAt: serverTimestamp(),
  });
  return res.json({ ok: true });
});

async function activateTrialFromVerifiedMandate(subscriptionId: string, paymentId: string, expectedUid?: string) {
  const subRef = db.doc(`subscriptions/${subscriptionId}`);
  await db.runTransaction(async (tx) => {
    const subSnap = await tx.get(subRef);
    if (!subSnap.exists) return;
    const sub = subSnap.data()!;
    if (expectedUid && sub.userId !== expectedUid) throw new Error('SUBSCRIPTION_OWNERSHIP_MISMATCH');
    if (sub.status === 'TRIALING' || sub.status === 'ACTIVE') return; // Idempotent

    const planSnap = await tx.get(db.doc(`subscription_plans/${sub.planId}`));
    const plan = planSnap.data() || { trialCredits: 0, trialDurationDays: 7, name: sub.planName };
    const trialEnds = new Date(Date.now() + Number(plan.trialDurationDays || 7) * 86_400_000);
    const walletRef = db.doc(`user_wallets/${sub.userId}`);
    const wSnap = await tx.get(walletRef);
    const w = wSnap.data() || { paidCredits: 0, bonusCredits: 0, trialCredits: 0, reservedCredits: 0 };
    const prev = Number(w.paidCredits || 0) + Number(w.bonusCredits || 0) + Number(w.trialCredits || 0);
    const grant = Number(plan.trialCredits || 0);

    tx.update(subRef, {
      status: 'TRIALING',
      autoPayStatus: 'Mandate Authorized',
      mandateReference: paymentId,
      trialEndsAt: trialEnds,
      nextBillingAt: trialEnds,
    });
    tx.set(db.doc(`users/${sub.userId}`), { trialEligible: false }, { merge: true });
    if (grant > 0) {
      tx.set(walletRef, { ...w, trialCredits: Number(w.trialCredits || 0) + grant, updatedAt: serverTimestamp() }, { merge: true });
      tx.set(db.doc(`credit_transactions/${crypto.randomUUID()}`), {
        userId: sub.userId,
        type: 'TRIAL_GRANT',
        amount: grant,
        previousBalance: prev,
        newBalance: prev + grant,
        referenceId: subscriptionId,
        note: `Verified free trial credits (${plan.name})`,
        status: 'COMPLETED',
        timestamp: serverTimestamp(),
      });
    }
  });
}

// ---- Cryptographically Verified, Idempotent Razorpay Webhooks ----
app.post('/api/v1/webhooks/razorpay', async (req: AuthedRequest, res: Response) => {
  const signature = req.header('X-Razorpay-Signature');
  if (!signature || !req.rawBody || !verifyWebhookSignature(req.rawBody, signature)) {
    return res.status(401).json({ error: 'Invalid webhook signature.' });
  }

  const eventId = req.header('X-Razorpay-Event-Id') || crypto.createHash('sha256').update(req.rawBody).digest('hex');
  const eventRef = db.doc(`webhook_events/${eventId}`);
  const alreadyHandled = await db.runTransaction(async (tx) => {
    const snap = await tx.get(eventRef);
    if (snap.exists) return true;
    tx.set(eventRef, { event: req.body?.event || 'unknown', receivedAt: serverTimestamp() });
    return false;
  });

  if (alreadyHandled) return res.json({ status: 'duplicate_ignored' });

  const eventType = String(req.body?.event || '');
  const subEntity = req.body?.payload?.subscription?.entity;
  const payEntity = req.body?.payload?.payment?.entity;

  if (eventType === 'subscription.authenticated' && subEntity?.id) {
    await activateTrialFromVerifiedMandate(subEntity.id, payEntity?.id || 'webhook_mandate');
  } else if (eventType === 'subscription.charged' && subEntity?.id && payEntity?.id) {
    await db.doc(`subscriptions/${subEntity.id}`).set(
      {
        status: 'ACTIVE',
        autoPayStatus: 'Active Recurring Mandate',
        lastPaymentId: payEntity.id,
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );
  } else if ((eventType === 'subscription.cancelled' || eventType === 'subscription.halted') && subEntity?.id) {
    await db.doc(`subscriptions/${subEntity.id}`).set(
      {
        status: eventType === 'subscription.cancelled' ? 'CANCELLED' : 'EXPIRED',
        autoPayStatus: eventType === 'subscription.cancelled' ? 'Mandate Cancelled' : 'Mandate Halted',
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );
  }

  return res.status(200).json({ status: 'processed', event: eventType });
});

app.use('/api/v1/admin', adminRouter);

// Generic error handler — never expose internal stack traces
app.use((err: Error, _req: express.Request, res: Response, _next: express.NextFunction) => {
  console.error('[styleoai-backend]', err.message);
  res.status(500).json({ error: 'Internal server error.' });
});

app.listen(CONFIG.port, () => {
  console.log(`StyleoAI backend listening on :${CONFIG.port} (env=${CONFIG.nodeEnv})`);
});
