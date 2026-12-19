const crypto = require('crypto');
const { onRequest } = require('firebase-functions/v2/https');
const admin = require('firebase-admin');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');

admin.initializeApp();

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  'ai-studio-android-aquapure-98f1d723-3d6b-4611-99e7-0345b729fe77';

function getDb() {
  return getFirestore(admin.app(), DATABASE_ID);
}

async function verifyCaller(req) {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) {
    return null;
  }
  const idToken = header.slice('Bearer '.length).trim();
  if (!idToken) return null;
  try {
    return await admin.auth().verifyIdToken(idToken);
  } catch {
    return null;
  }
}

exports.createRazorpayOrder = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  const decoded = await verifyCaller(req);
  if (!decoded) {
    res.status(401).json({ error: 'Unauthorized Firebase ID token required' });
    return;
  }

  const keyId = process.env.RAZORPAY_KEY_ID;
  const keySecret = process.env.RAZORPAY_KEY_SECRET;
  if (!keyId || !keySecret) {
    res.status(503).json({
      error: 'RAZORPAY_KEY_ID / RAZORPAY_KEY_SECRET not configured in Cloud Functions environment.',
    });
    return;
  }

  const { amountInPaise, receipt, currency = 'INR' } = req.body || {};
  const amount = Number(amountInPaise);
  if (!Number.isInteger(amount) || amount < 100 || typeof receipt !== 'string' || !receipt) {
    res.status(400).json({ error: 'Invalid amountInPaise (>= 100) or receipt' });
    return;
  }

  try {
    const authToken = Buffer.from(`${keyId}:${keySecret}`).toString('base64');
    const rzpRes = await fetch('https://api.razorpay.com/v1/orders', {
      method: 'POST',
      headers: {
        Authorization: `Basic ${authToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        amount,
        currency,
        receipt: receipt.slice(0, 40),
        notes: { uid: decoded.uid, source: 'aquapure-android' },
      }),
    });

    const data = await rzpRes.json();
    if (!rzpRes.ok) {
      res.status(rzpRes.status).json({ error: data.error?.description || 'Razorpay API error' });
      return;
    }

    res.status(200).json({
      orderId: data.id,
      amount: data.amount,
      currency: data.currency,
    });
  } catch (err) {
    res.status(500).json({ error: err.message || 'Failed to create Razorpay order' });
  }
});

exports.verifyRazorpayPayment = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  const decoded = await verifyCaller(req);
  if (!decoded) {
    res.status(401).json({ error: 'Unauthorized Firebase ID token required' });
    return;
  }

  const keySecret = process.env.RAZORPAY_KEY_SECRET;
  if (!keySecret) {
    res.status(503).json({ error: 'RAZORPAY_KEY_SECRET not configured' });
    return;
  }

  const { razorpay_order_id, razorpay_payment_id, razorpay_signature, orderNumber } =
    req.body || {};

  if (
    typeof razorpay_order_id !== 'string' ||
    typeof razorpay_payment_id !== 'string' ||
    typeof razorpay_signature !== 'string' ||
    !razorpay_order_id ||
    !razorpay_payment_id ||
    !razorpay_signature
  ) {
    res.status(400).json({ error: 'Missing razorpay_order_id, razorpay_payment_id, or signature' });
    return;
  }

  const expectedHex = crypto
    .createHmac('sha256', keySecret)
    .update(`${razorpay_order_id}|${razorpay_payment_id}`)
    .digest('hex');

  const expectedBuf = Buffer.from(expectedHex, 'utf8');
  const actualBuf = Buffer.from(razorpay_signature, 'utf8');

  const verified =
    expectedBuf.length === actualBuf.length && crypto.timingSafeEqual(expectedBuf, actualBuf);

  if (!verified) {
    res.status(400).json({ verified: false, error: 'Invalid Razorpay signature' });
    return;
  }

  // Optionally mark existing order as PAID after verifying ownership
  if (typeof orderNumber === 'string' && /^[a-zA-Z0-9_-]{4,128}$/.test(orderNumber)) {
    const db = getDb();
    const orderRef = db.collection('orders').doc(orderNumber);
    const snap = await orderRef.get();
    if (snap.exists && snap.data()?.userId === decoded.uid) {
      await orderRef.update({
        paymentStatus: 'PAID',
        razorpayPaymentId: razorpay_payment_id,
        razorpayOrderId: razorpay_order_id,
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
  }

  res.status(200).json({ verified: true, paymentId: razorpay_payment_id });
});
