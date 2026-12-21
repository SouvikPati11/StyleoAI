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

async function razorpayRequest<T>(method: string, path: string, body?: unknown): Promise<T> {
  const response = await fetch(`https://api.razorpay.com/v1${path}`, {
    method,
    headers: {
      Authorization: authHeader(),
      'Content-Type': 'application/json',
    },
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

export function verifyOrderPaymentSignature(orderId: string, paymentId: string, signature: string): boolean {
  assertRazorpayConfigured();
  const expected = crypto
    .createHmac('sha256', CONFIG.razorpayKeySecret)
    .update(`${orderId}|${paymentId}`)
    .digest('hex');
  return verifyTimingSafeHex(expected, signature);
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
