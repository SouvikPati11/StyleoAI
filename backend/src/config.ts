import * as admin from 'firebase-admin';

if (!admin.apps.length) {
  const projectId = process.env.FIREBASE_PROJECT_ID || undefined;
  const storageBucket = process.env.FIREBASE_STORAGE_BUCKET || undefined;
  admin.initializeApp({
    ...(projectId ? { projectId } : {}),
    ...(storageBucket ? { storageBucket } : {}),
  });
}

export const db = admin.firestore();
export const authAdmin = admin.auth();
export const appCheckAdmin = admin.appCheck();
export const storageAdmin = admin.storage();

const razorpayKeyId = process.env.RAZORPAY_KEY_ID || '';
const razorpayKeySecret = process.env.RAZORPAY_KEY_SECRET || '';
const testRazorpayKeyId =
  process.env.RAZORPAY_TEST_KEY_ID ||
  (razorpayKeyId.startsWith('rzp_test_') ? razorpayKeyId : '');
const testRazorpayKeySecret =
  process.env.RAZORPAY_TEST_KEY_SECRET ||
  (razorpayKeyId.startsWith('rzp_test_') ? razorpayKeySecret : '');
const razorpayMode: 'LIVE' | 'TEST' | 'UNCONFIGURED' = razorpayKeyId.startsWith('rzp_live_')
  ? 'LIVE'
  : razorpayKeyId.startsWith('rzp_test_') || testRazorpayKeyId.startsWith('rzp_test_')
    ? 'TEST'
    : 'UNCONFIGURED';
const demoPaymentsEnabled =
  razorpayMode !== 'LIVE' &&
  (process.env.DEMO_PAYMENTS_ENABLED === 'true' ||
    process.env.NODE_ENV !== 'production' ||
    razorpayMode === 'TEST');

export const CONFIG = {
  port: Number(process.env.PORT || 8080),
  nodeEnv: process.env.NODE_ENV || 'development',
  allowedOrigins: (process.env.ALLOWED_ORIGINS || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean),
  enforceAppCheck: process.env.ENFORCE_APP_CHECK === 'true',
  geminiApiKey: process.env.GEMINI_API_KEY || '',
  defaultModels: {
    gemini_image_standard: process.env.GEMINI_MODEL_STANDARD || 'gemini-nano-banana-2.1',
    gemini_image_pro: process.env.GEMINI_MODEL_PRO || 'gemini-3-pro-image',
    gemini_image_lite: process.env.GEMINI_MODEL_LITE || 'gemini-3.1-flash-lite-image',
  } as Record<string, string>,
  razorpayKeyId,
  razorpayKeySecret,
  razorpayWebhookSecret: process.env.RAZORPAY_WEBHOOK_SECRET || '',
  razorpayMode,
  testRazorpayKeyId,
  testRazorpayKeySecret,
  demoPaymentsEnabled,
  tasksWorkerSecret: process.env.TASKS_WORKER_SECRET || '',
  maxUploadBytes: 10 * 1024 * 1024,
  allowedImageMimeTypes: new Set(['image/jpeg', 'image/jpg', 'image/png', 'image/webp']),
};

export const serverTimestamp = () => admin.firestore.FieldValue.serverTimestamp();
export const incrementField = (delta: number) => admin.firestore.FieldValue.increment(delta);
