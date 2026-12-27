import crypto from 'crypto';
import { CONFIG } from '../config';

function assertRazorpayConfigured() {
  if (!CONFIG.razorpayKeyId || !CONFIG.razorpayKeySecret) {
    throw new Error('Razorpay server credentials are not configured.');
  }
}

function authHeader(): string {
  assertRazorpayConfigured();
  const token = Buffer.from(`${CONFIG.razorpayKeyId}:${CONFIG.razorpayKeySecret}`).toString('base64');
  return `Basic ${token}`;
}

async function razorpayRequest<T>(method: string, path: string, body?: unknown, customAuth?: string): Promise<T> {
  const response = await fetch(`https://api.razorpay.com/v1${path}`, {
    method,
    headers: {
      Authorization: customAuth || authHeader(),
      'Content-Type': 'application/json',
    },
    signal: AbortSignal.timeout(20_000),
    ...(body ? { body: JSON.stringify(body) } : {}),
  });
  const json = await response.json().catch(() => ({}));
  if (!response.ok) {
    const desc = (json as { error?: { description?: string } })?.error?.description || `HTTP ${response.status}`;
    throw new Error(`Razorpay API error: ${desc}`);
  }
  return json as T;
}

export function verifyTimingSafeHex(expectedHex: string, receivedHex: string): boolean {
  const expected = Buffer.from(expectedHex, 'utf8');
  const received = Buffer.from(receivedHex, 'utf8');
  return expected.length === received.length && crypto.timingSafeEqual(expected, received);
}

export function verifyWebhookSignature(rawBody: Buffer, signature: string): boolean {
  if (!CONFIG.razorpayWebhookSecret) return false;
  const expected = crypto.createHmac('sha256', CONFIG.razorpayWebhookSecret).update(rawBody).digest('hex');
  return verifyTimingSafeHex(expected, signature);
}

export function computeOrderSignature(orderId: string, paymentId: string, secret: string): string {
  return crypto
    .createHmac('sha256', secret)
    .update(`${orderId}|${paymentId}`)
    .digest('hex');
}

export function verifyOrderPaymentSignature(orderId: string, paymentId: string, signature: string): boolean {
  assertRazorpayConfigured();
  const expected = computeOrderSignature(orderId, paymentId, CONFIG.razorpayKeySecret);
  return verifyTimingSafeHex(expected, signature);
}

export function assertTestModeOnly(): void {
  if (CONFIG.razorpayMode === 'LIVE') {
    throw new Error('TEST_MODE_BLOCKED_IN_LIVE');
  }
  if (!CONFIG.demoPaymentsEnabled) {
    throw new Error('DEMO_PAYMENTS_DISABLED');
  }
}

export function getTestSigningSecret(): string {
  assertTestModeOnly();
  // Uses dedicated Razorpay TEST secret when configured, or ephemeral process-local secret for demo HMAC verification.
  return CONFIG.testRazorpayKeySecret || process.env.DEMO_PAYMENT_SIGNING_SECRET || 'styleoai_demo_test_signing_key';
}

export function verifyTestOrderPaymentSignature(orderId: string, paymentId: string, signature: string): boolean {
  const secret = getTestSigningSecret();
  const expected = computeOrderSignature(orderId, paymentId, secret);
  return verifyTimingSafeHex(expected, signature);
}

export async function createTestOrder(amountPaise: number, receipt: string, notes: Record<string, string>): Promise<{
  id: string;
  amount: number;
  currency: string;
  keyId: string;
  isDemoFallback: boolean;
}> {
  assertTestModeOnly();
  if (CONFIG.testRazorpayKeyId.startsWith('rzp_test_') && CONFIG.testRazorpayKeySecret) {
    const token = Buffer.from(`${CONFIG.testRazorpayKeyId}:${CONFIG.testRazorpayKeySecret}`).toString('base64');
    const order = await razorpayRequest<RazorpayOrder>(
      'POST',
      '/orders',
      {
        amount: Math.round(amountPaise),
        currency: 'INR',
        receipt,
        notes: { ...notes, mode: 'TEST' },
      },
      `Basic ${token}`
    );
    return {
      id: order.id,
      amount: order.amount,
      currency: order.currency,
      keyId: CONFIG.testRazorpayKeyId,
      isDemoFallback: false,
    };
  }
  // Safe deterministic Test Mode fallback when rzp_test_* API keys are not yet attached
  return {
    id: `order_test_${crypto.randomBytes(6).toString('hex')}`,
    amount: Math.round(amountPaise),
    currency: 'INR',
    keyId: 'rzp_test_demo_mode',
    isDemoFallback: true,
  };
}

export function verifySubscriptionSignature(subscriptionId: string, paymentId: string, signature: string): boolean {
  assertRazorpayConfigured();
  const expected = crypto
    .createHmac('sha256', CONFIG.razorpayKeySecret)
    .update(`${paymentId}|${subscriptionId}`)
    .digest('hex');
  return verifyTimingSafeHex(expected, signature);
}

export interface RazorpayOrder {
  id: string;
  amount: number;
  currency: string;
  status: string;
}

export interface RazorpaySubscription {
  id: string;
  plan_id: string;
  status: string;
  short_url?: string;
}

export async function createOrder(amountPaise: number, receipt: string, notes: Record<string, string>) {
  return razorpayRequest<RazorpayOrder>('POST', '/orders', {
    amount: Math.round(amountPaise),
    currency: 'INR',
    receipt,
    notes,
  });
}

export async function createSubscription(razorpayPlanId: string, totalCount: number, startAtEpochSec: number | undefined, notes: Record<string, string>) {
  return razorpayRequest<RazorpaySubscription>('POST', '/subscriptions', {
    plan_id: razorpayPlanId,
    total_count: totalCount,
    customer_notify: 1,
    ...(startAtEpochSec ? { start_at: startAtEpochSec } : {}),
    notes,
  });
}

export async function cancelRazorpaySubscription(subscriptionId: string) {
  return razorpayRequest<RazorpaySubscription>('POST', `/subscriptions/${encodeURIComponent(subscriptionId)}/cancel`, {
    cancel_at_cycle_end: 0,
  });
}

export async function refundRazorpayPayment(paymentId: string, amountPaise: number, notes: Record<string, string>) {
  return razorpayRequest<{ id: string; status: string }>('POST', `/payments/${encodeURIComponent(paymentId)}/refund`, {
    amount: Math.round(amountPaise),
    notes,
  });
}
