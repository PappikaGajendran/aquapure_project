const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CUSTOMER_A = "cust_alice";
const CUSTOMER_B = "cust_bob";
const DEALER_UID = "dealer_101";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "pappipappika@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(ms = 2000) {
  return new Date(Date.now() - ms);
}

function validProductPayload() {
  const now = pastDate(5000);
  return {
    name: "AquaPure RO+UV Pro 12L",
    sku: "AQP-PUR-001",
    description: "8-stage RO+UV+UF+TDS Mineralizer smart wall purifier.",
    category: "Water Purifiers",
    customerPrice: 16999,
    stockQuantity: 25,
    rating: 4.8,
    reviewCount: 142,
    available: true,
    imageKey: "ic_prod_ro_wall",
    stages: "8-Stage RO+UV+UF+Alkaline",
    capacity: "12L Tank",
    warrantyMonths: 24,
    featured: true,
    bestSeller: true,
    recentlyAdded: false,
    recommended: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validDealerProductPayload(productId = "aqp_pur_001") {
  return {
    productId,
    sku: "AQP-PUR-001",
    wholesalePrice: 11850,
    minBulkQty: 5,
    bulkTierQty: 15,
    bulkTierDiscountPercent: 8.0,
    updatedAt: pastDate(3000),
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are blocked from all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("products").get());
  await assertFails(unauth.collection("dealerProducts").get());
  await assertFails(unauth.collection("orders").get());
  await assertFails(unauth.collection("customers").doc(CUSTOMER_A).get());
});

test("Products readable by signed-in users; writable only by Admin", async () => {
  const custDb = testEnv.authenticatedContext(CUSTOMER_A, { email: "alice@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertFails(custDb.collection("products").doc("aqp_pur_001").set(validProductPayload()));
  await assertSucceeds(adminDb.collection("products").doc("aqp_pur_001").set(validProductPayload()));
  await assertSucceeds(custDb.collection("products").get());
  await assertSucceeds(custDb.collection("products").doc("aqp_pur_001").get());
});

test("Wholesale prices in dealerProducts are isolated from Customers and Pending Dealers", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(adminDb.collection("dealerProducts").doc("aqp_pur_001").set(validDealerProductPayload()));

  const custDb = testEnv.authenticatedContext(CUSTOMER_A, { email: "alice@example.com", email_verified: true }).firestore();
  await assertFails(custDb.collection("dealerProducts").get());
  await assertFails(custDb.collection("dealerProducts").doc("aqp_pur_001").get());

  // Pending dealer cannot read wholesale prices
  const dealerDb = testEnv.authenticatedContext(DEALER_UID, { email: "dealer@example.com", email_verified: true }).firestore();
  const now = pastDate(5000);
  await assertSucceeds(
    dealerDb.collection("dealers").doc(DEALER_UID).set({
      userId: DEALER_UID,
      role: "DEALER",
      businessName: "HydroTrade Distributors",
      ownerName: "Vikram Patel",
      email: "dealer@example.com",
      phone: "9876543210",
      gstNumber: "27AABCH1234F1Z5",
      city: "Pune",
      address: "Plot 14, Industrial Estate, Pune",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(dealerDb.collection("dealerProducts").get());
  await assertFails(dealerDb.collection("dealers").doc(DEALER_UID).collection("cart").get());

  // Dealer cannot self-approve
  await assertFails(
    dealerDb.collection("dealers").doc(DEALER_UID).update({
      status: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );

  // Admin approves dealer -> wholesale catalog unlocks
  await assertSucceeds(
    adminDb.collection("dealers").doc(DEALER_UID).update({
      status: "APPROVED",
      adminNotes: "GST verified",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(dealerDb.collection("dealerProducts").get());
  await assertSucceeds(dealerDb.collection("dealerProducts").doc("aqp_pur_001").get());
});

test("Customer profile, address, and notification ownership isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_A, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(CUSTOMER_B, { email: "bob@example.com", email_verified: true }).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("customers").doc(CUSTOMER_A).set({
      userId: CUSTOMER_A,
      fullName: "Alice Sharma",
      email: "alice@example.com",
      phone: "9988776655",
      referralCode: "AQUAALICE1",
      referralCredits: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject cross-user reads and credit tampering
  await assertFails(bobDb.collection("customers").doc(CUSTOMER_A).get());
  await assertFails(
    aliceDb.collection("customers").doc(CUSTOMER_A).update({
      referralCredits: 5000,
      updatedAt: pastDate(1000),
    })
  );

  // Valid partial profile update
  await assertSucceeds(
    aliceDb.collection("customers").doc(CUSTOMER_A).update({
      fullName: "Alice S.",
      phone: "9988776600",
      updatedAt: pastDate(1000),
    })
  );

  // Address subcollection
  await assertSucceeds(
    aliceDb.collection("customers").doc(CUSTOMER_A).collection("addresses").doc("addr_1").set({
      userId: CUSTOMER_A,
      label: "Home",
      recipientName: "Alice Sharma",
      phone: "9988776600",
      addressLine: "42 Marine Drive",
      city: "Mumbai",
      pincode: "400001",
      latitude: 18.9432,
      longitude: 72.8235,
      defaultAddress: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("customers").doc(CUSTOMER_A).collection("addresses").get());
  await assertSucceeds(aliceDb.collection("customers").doc(CUSTOMER_A).collection("addresses").get());
});

test("Orders and ServiceBookings enforce ownership, unique ID match, and query filtering", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_A, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(CUSTOMER_B, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = pastDate(5000);
  const orderId = "AQP-20261218-1001";

  const orderPayload = {
    userId: CUSTOMER_A,
    orderNumber: orderId,
    orderType: "CUSTOMER",
    customerName: "Alice Sharma",
    customerEmail: "alice@example.com",
    customerPhone: "9988776600",
    deliveryAddress: "42 Marine Drive, Mumbai 400001",
    latitude: 18.9432,
    longitude: 72.8235,
    items: [
      {
        productId: "aqp_pur_001",
        name: "AquaPure RO+UV Pro 12L",
        qty: 1,
        unitPrice: 16999,
      },
    ],
    itemCount: 1,
    subtotal: 16999,
    discountAmount: 0,
    deliveryFee: 0,
    totalAmount: 16999,
    paymentMethod: "RAZORPAY_TEST",
    paymentStatus: "PAID",
    razorpayPaymentId: "pay_test_998877",
    orderStatus: "PLACED",
    emailStatus: "Not Configured",
    smsStatus: "Not Configured",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(aliceDb.collection("orders").doc(orderId).set(orderPayload));
  // Filtered query succeeds for owner, unfiltered fails for non-admin
  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", CUSTOMER_A).get());
  await assertFails(aliceDb.collection("orders").get());
  await assertFails(bobDb.collection("orders").doc(orderId).get());

  // Customer cannot escalate orderStatus to DELIVERED
  await assertFails(
    aliceDb.collection("orders").doc(orderId).update({
      orderStatus: "DELIVERED",
      updatedAt: pastDate(1000),
    })
  );

  // Admin can list all orders and update status
  await assertSucceeds(adminDb.collection("orders").get());
  await assertSucceeds(
    adminDb.collection("orders").doc(orderId).update({
      orderStatus: "CONFIRMED",
      updatedAt: pastDate(1000),
    })
  );

  // Service booking
  await assertSucceeds(
    aliceDb.collection("serviceBookings").doc("SRV-20261218-01").set({
      userId: CUSTOMER_A,
      bookingCode: "SRV-20261218-01",
      customerName: "Alice Sharma",
      customerPhone: "9988776600",
      customerEmail: "alice@example.com",
      serviceCategory: "Routine RO Service",
      purifierModel: "AquaPure RO+UV Pro 12L",
      preferredDate: "2026-12-20",
      address: "42 Marine Drive, Mumbai",
      latitude: 18.9432,
      longitude: 72.8235,
      notes: "Annual membrane check",
      status: "REQUESTED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("serviceBookings").where("userId", "==", CUSTOMER_A).get());
  await assertFails(bobDb.collection("serviceBookings").where("userId", "==", CUSTOMER_A).get());
});

test("Customer saved cart enforces owner isolation, quantity bounds, and updates", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_A, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(CUSTOMER_B, { email: "bob@example.com", email_verified: true }).firestore();
  const now = pastDate(4000);
  const cartRef = aliceDb.collection("customers").doc(CUSTOMER_A).collection("cart").doc("aqp_pur_001");

  // Invalid quantity (0) is rejected
  await assertFails(
    cartRef.set({
      userId: CUSTOMER_A,
      productId: "aqp_pur_001",
      productName: "AquaPure Glacier RO+UV+UF Pro",
      sku: "AQP-PUR-001",
      category: "Water Purifiers",
      imageKey: "ic_prod_ro_wall",
      unitPrice: 16999,
      quantity: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid add to cart succeeds
  await assertSucceeds(
    cartRef.set({
      userId: CUSTOMER_A,
      productId: "aqp_pur_001",
      productName: "AquaPure Glacier RO+UV+UF Pro",
      sku: "AQP-PUR-001",
      category: "Water Purifiers",
      imageKey: "ic_prod_ro_wall",
      unitPrice: 16999,
      quantity: 2,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("customers").doc(CUSTOMER_A).collection("cart").get());
  await assertFails(bobDb.collection("customers").doc(CUSTOMER_A).collection("cart").doc("aqp_pur_001").delete());

  // Owner can list, update quantity, and remove item
  await assertSucceeds(aliceDb.collection("customers").doc(CUSTOMER_A).collection("cart").get());
  await assertSucceeds(
    cartRef.update({
      quantity: 3,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(cartRef.delete());
});

test("Approved dealer bulk cart & DEALER orders are protected from customers and pending dealers", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const custDb = testEnv.authenticatedContext(CUSTOMER_A, { email: "alice@example.com", email_verified: true }).firestore();
  const dealerDb = testEnv.authenticatedContext(DEALER_UID, { email: "dealer@example.com", email_verified: true }).firestore();
  const now = pastDate(5000);

  // Customer cannot impersonate a dealer or create DEALER order
  await assertFails(
    custDb.collection("dealers").doc(CUSTOMER_A).set({
      userId: CUSTOMER_A,
      role: "ADMIN",
      businessName: "Fake Firm",
      ownerName: "Alice",
      email: "alice@example.com",
      phone: "9988776655",
      gstNumber: "27AAAAA0000A1Z5",
      city: "Mumbai",
      address: "Marine Drive",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Register & approve dealer
  await assertSucceeds(
    dealerDb.collection("dealers").doc(DEALER_UID).set({
      userId: DEALER_UID,
      role: "DEALER",
      businessName: "HydroTrade Distributors",
      ownerName: "Vikram Patel",
      email: "dealer@example.com",
      phone: "9876543210",
      gstNumber: "27AABCH1234F1Z5",
      city: "Pune",
      address: "Plot 14, Industrial Estate, Pune",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("dealers").doc(DEALER_UID).update({
      status: "APPROVED",
      adminNotes: "Verified",
      updatedAt: pastDate(1000),
    })
  );

  const dCartRef = dealerDb.collection("dealers").doc(DEALER_UID).collection("cart").doc("aqp_pur_001");
  // Quantity below MOQ (2 < minBulkQty 5) fails
  await assertFails(
    dCartRef.set({
      userId: DEALER_UID,
      productId: "aqp_pur_001",
      productName: "AquaPure Glacier RO+UV+UF Pro",
      sku: "AQP-PUR-001",
      category: "Water Purifiers",
      imageKey: "ic_prod_ro_wall",
      wholesalePrice: 11850,
      minBulkQty: 5,
      bulkTierQty: 15,
      bulkTierDiscountPercent: 8.0,
      quantity: 2,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Approved dealer adds MOQ bulk quantity
  await assertSucceeds(
    dCartRef.set({
      userId: DEALER_UID,
      productId: "aqp_pur_001",
      productName: "AquaPure Glacier RO+UV+UF Pro",
      sku: "AQP-PUR-001",
      category: "Water Purifiers",
      imageKey: "ic_prod_ro_wall",
      wholesalePrice: 11850,
      minBulkQty: 5,
      bulkTierQty: 15,
      bulkTierDiscountPercent: 8.0,
      quantity: 10,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer cannot read or modify dealer's cart
  await assertFails(custDb.collection("dealers").doc(DEALER_UID).collection("cart").get());

  // Approved dealer can update bulk cart qty & place DEALER order
  await assertSucceeds(
    dCartRef.update({
      quantity: 15,
      updatedAt: pastDate(1000),
    })
  );

  const dealerOrderId = "AQP-20261218-9001";
  await assertSucceeds(
    dealerDb.collection("orders").doc(dealerOrderId).set({
      userId: DEALER_UID,
      orderNumber: dealerOrderId,
      orderType: "DEALER",
      customerName: "HydroTrade Distributors",
      customerEmail: "dealer@example.com",
      customerPhone: "9876543210",
      deliveryAddress: "Plot 14, Industrial Estate, Pune",
      latitude: 18.5204,
      longitude: 73.8567,
      items: [{ productId: "aqp_pur_001", name: "AquaPure Glacier RO+UV+UF Pro", qty: 15, unitPrice: 10902 }],
      itemCount: 15,
      subtotal: 163530,
      discountAmount: 0,
      deliveryFee: 0,
      totalAmount: 163530,
      paymentMethod: "DEALER_INVOICE",
      paymentStatus: "PENDING",
      orderStatus: "PLACED",
      emailStatus: "Not Configured",
      smsStatus: "Not Configured",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer cannot place a DEALER order
  await assertFails(
    custDb.collection("orders").doc("AQP-20261218-9002").set({
      userId: CUSTOMER_A,
      orderNumber: "AQP-20261218-9002",
      orderType: "DEALER",
      customerName: "Alice",
      customerEmail: "alice@example.com",
      customerPhone: "9988776655",
      deliveryAddress: "Marine Drive, Mumbai",
      latitude: 18.9432,
      longitude: 72.8235,
      items: [{ productId: "aqp_pur_001", name: "AquaPure Glacier RO+UV+UF Pro", qty: 5, unitPrice: 11850 }],
      itemCount: 5,
      subtotal: 59250,
      discountAmount: 0,
      deliveryFee: 0,
      totalAmount: 59250,
      paymentMethod: "DEALER_INVOICE",
      paymentStatus: "PENDING",
      orderStatus: "PLACED",
      emailStatus: "Not Configured",
      smsStatus: "Not Configured",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Dealer registration enforces validation, duplicate/status protections, and adminNotes preservation on update", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const dealerDb = testEnv.authenticatedContext(DEALER_UID, { email: "dealer@example.com", email_verified: true }).firestore();
  const now = pastDate(5000);

  // Cannot create dealer doc with status APPROVED
  await assertFails(
    dealerDb.collection("dealers").doc(DEALER_UID).set({
      userId: DEALER_UID,
      role: "DEALER",
      businessName: "HydroTrade Distributors",
      ownerName: "Vikram Patel",
      email: "dealer@example.com",
      phone: "9876543210",
      gstNumber: "27AABCH1234F1Z5",
      city: "Pune",
      address: "Plot 14, Industrial Estate, Pune",
      status: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot create dealer doc with short GST or missing email
  await assertFails(
    dealerDb.collection("dealers").doc(DEALER_UID).set({
      userId: DEALER_UID,
      role: "DEALER",
      businessName: "HydroTrade Distributors",
      ownerName: "Vikram Patel",
      email: "dealer@example.com",
      phone: "9876543210",
      gstNumber: "123",
      city: "Pune",
      address: "Plot 14, Industrial Estate, Pune",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    dealerDb.collection("dealers").doc(DEALER_UID).set({
      userId: DEALER_UID,
      role: "DEALER",
      businessName: "HydroTrade Distributors",
      ownerName: "Vikram Patel",
      phone: "9876543210",
      gstNumber: "27AABCH1234F1Z5",
      city: "Pune",
      address: "Plot 14, Industrial Estate, Pune",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid PENDING creation succeeds
  await assertSucceeds(
    dealerDb.collection("dealers").doc(DEALER_UID).set({
      userId: DEALER_UID,
      role: "DEALER",
      businessName: "HydroTrade Distributors",
      ownerName: "Vikram Patel",
      email: "dealer@example.com",
      phone: "9876543210",
      gstNumber: "27AABCH1234F1Z5",
      city: "Pune",
      address: "Plot 14, Industrial Estate, Pune",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // PENDING dealer can update editable business fields while keeping status PENDING
  await assertSucceeds(
    dealerDb.collection("dealers").doc(DEALER_UID).update({
      businessName: "HydroTrade Aqua Distributors",
      gstNumber: "27AABCH1234F1Z6",
      updatedAt: pastDate(2000),
    })
  );

  // Admin rejects dealer and adds adminNotes
  await assertSucceeds(
    adminDb.collection("dealers").doc(DEALER_UID).update({
      status: "REJECTED",
      adminNotes: "Invalid GST",
      updatedAt: pastDate(1500),
    })
  );

  // REJECTED dealer CAN update editable fields while leaving status REJECTED and adminNotes unchanged
  await assertSucceeds(
    dealerDb.collection("dealers").doc(DEALER_UID).update({
      businessName: "HydroTrade Aqua Pvt Ltd",
      gstNumber: "27AABCU9603R1ZM",
      updatedAt: pastDate(1000),
    })
  );

  // REJECTED dealer CANNOT modify adminNotes or change status to PENDING/APPROVED
  await assertFails(
    dealerDb.collection("dealers").doc(DEALER_UID).update({
      adminNotes: "Self cleared",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    dealerDb.collection("dealers").doc(DEALER_UID).update({
      status: "PENDING",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    dealerDb.collection("dealers").doc(DEALER_UID).update({
      status: "APPROVED",
      updatedAt: pastDate(500),
    })
  );

  // Admin approves dealer -> APPROVED dealer CANNOT modify their own dealer doc
  await assertSucceeds(
    adminDb.collection("dealers").doc(DEALER_UID).update({
      status: "APPROVED",
      adminNotes: "GST verified",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    dealerDb.collection("dealers").doc(DEALER_UID).update({
      businessName: "Tampered Name",
      updatedAt: pastDate(100),
    })
  );
});

test("Customer orders enforce payment integrity, total math, line items, and cancellation rules", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_A, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(CUSTOMER_B, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = pastDate(5000);

  function baseCustomerOrder(orderId, overrides = {}) {
    return {
      userId: CUSTOMER_A,
      orderNumber: orderId,
      orderType: "CUSTOMER",
      customerName: "Alice Sharma",
      customerEmail: "alice@example.com",
      customerPhone: "9988776600",
      deliveryAddress: "42 Marine Drive, Mumbai 400001",
      latitude: 18.9432,
      longitude: 72.8235,
      items: [
        { productId: "aqp_pur_001", name: "AquaPure Glacier RO+UV+UF Pro 12L", sku: "AQP-PUR-001", qty: 1, unitPrice: 16999 },
      ],
      itemCount: 1,
      subtotal: 16999,
      discountAmount: 500,
      deliveryFee: 0,
      totalAmount: 16499,
      paymentMethod: "CASH_ON_DELIVERY",
      paymentStatus: "PENDING",
      orderStatus: "PLACED",
      emailStatus: "Not Configured",
      smsStatus: "Not Configured",
      createdAt: now,
      updatedAt: now,
      ...overrides,
    };
  }

  // Cannot forge PAID status on Cash on Delivery
  await assertFails(
    aliceDb.collection("orders").doc("AQP-20261218-2001").set(
      baseCustomerOrder("AQP-20261218-2001", { paymentStatus: "PAID" })
    )
  );

  // Cannot use DEALER_INVOICE on a CUSTOMER order
  await assertFails(
    aliceDb.collection("orders").doc("AQP-20261218-2002").set(
      baseCustomerOrder("AQP-20261218-2002", { paymentMethod: "DEALER_INVOICE" })
    )
  );

  // Cannot mark RAZORPAY_TEST order as PAID without razorpayPaymentId
  await assertFails(
    aliceDb.collection("orders").doc("AQP-20261218-2003").set(
      baseCustomerOrder("AQP-20261218-2003", { paymentMethod: "RAZORPAY_TEST", paymentStatus: "PAID" })
    )
  );

  // Cannot forge mismatched totalAmount or discountAmount > subtotal
  await assertFails(
    aliceDb.collection("orders").doc("AQP-20261218-2004").set(
      baseCustomerOrder("AQP-20261218-2004", { totalAmount: 1 })
    )
  );
  await assertFails(
    aliceDb.collection("orders").doc("AQP-20261218-2005").set(
      baseCustomerOrder("AQP-20261218-2005", { discountAmount: 20000, totalAmount: 0 })
    )
  );

  // Cannot submit order with qty=0 or unitPrice=0 in items[0]
  await assertFails(
    aliceDb.collection("orders").doc("AQP-20261218-2006").set(
      baseCustomerOrder("AQP-20261218-2006", {
        items: [{ productId: "aqp_pur_001", name: "Item", sku: "AQP-PUR-001", qty: 0, unitPrice: 16999 }],
      })
    )
  );
  await assertFails(
    aliceDb.collection("orders").doc("AQP-20261218-2007").set(
      baseCustomerOrder("AQP-20261218-2007", {
        items: [{ productId: "aqp_pur_001", name: "Item", sku: "AQP-PUR-001", qty: 1, unitPrice: 0 }],
      })
    )
  );

  // Valid Cash on Delivery order succeeds
  const codOrderId = "AQP-20261218-3001";
  await assertSucceeds(aliceDb.collection("orders").doc(codOrderId).set(baseCustomerOrder(codOrderId)));

  // Customer cannot alter totalAmount or deliveryAddress during update
  await assertFails(
    aliceDb.collection("orders").doc(codOrderId).update({
      totalAmount: 100,
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc(codOrderId).update({
      orderStatus: "CANCELLED",
      paymentStatus: "PAID",
      updatedAt: pastDate(2000),
    })
  );

  // Bob cannot cancel Alice's order
  await assertFails(
    bobDb.collection("orders").doc(codOrderId).update({
      orderStatus: "CANCELLED",
      updatedAt: pastDate(2000),
    })
  );

  // Owner CAN cancel their own PLACED order
  await assertSucceeds(
    aliceDb.collection("orders").doc(codOrderId).update({
      orderStatus: "CANCELLED",
      updatedAt: pastDate(1500),
    })
  );

  // Owner CANNOT cancel an order that Admin has already moved to CONFIRMED
  const confirmedOrderId = "AQP-20261218-3002";
  await assertSucceeds(aliceDb.collection("orders").doc(confirmedOrderId).set(baseCustomerOrder(confirmedOrderId)));
  await assertSucceeds(
    adminDb.collection("orders").doc(confirmedOrderId).update({
      orderStatus: "CONFIRMED",
      updatedAt: pastDate(1200),
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc(confirmedOrderId).update({
      orderStatus: "CANCELLED",
      updatedAt: pastDate(1000),
    })
  );
});

test("Customers, approved dealers, and unverified admin email are blocked from all admin-only operations", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const unverifiedAdminDb = testEnv.authenticatedContext("admin_unverified", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const custDb = testEnv.authenticatedContext(CUSTOMER_A, { email: "alice@example.com", email_verified: true }).firestore();
  const dealerDb = testEnv.authenticatedContext(DEALER_UID, { email: "dealer@example.com", email_verified: true }).firestore();
  const now = pastDate(5000);

  // Seed product, wholesale price, customer, dealer, order, and service booking
  await assertSucceeds(adminDb.collection("products").doc("aqp_pur_001").set(validProductPayload()));
  await assertSucceeds(adminDb.collection("dealerProducts").doc("aqp_pur_001").set(validDealerProductPayload()));
  await assertSucceeds(
    custDb.collection("customers").doc(CUSTOMER_A).set({
      userId: CUSTOMER_A,
      fullName: "Alice Sharma",
      email: "alice@example.com",
      phone: "9988776655",
      referralCode: "AQUAALICE1",
      referralCredits: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    dealerDb.collection("dealers").doc(DEALER_UID).set({
      userId: DEALER_UID,
      role: "DEALER",
      businessName: "HydroTrade Distributors",
      ownerName: "Vikram Patel",
      email: "dealer@example.com",
      phone: "9876543210",
      gstNumber: "27AABCH1234F1Z5",
      city: "Pune",
      address: "Plot 14, Industrial Estate, Pune",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("dealers").doc(DEALER_UID).update({
      status: "APPROVED",
      adminNotes: "Verified",
      updatedAt: pastDate(3000),
    })
  );
  const orderId = "AQP-20261218-5001";
  await assertSucceeds(
    custDb.collection("orders").doc(orderId).set({
      userId: CUSTOMER_A,
      orderNumber: orderId,
      orderType: "CUSTOMER",
      customerName: "Alice Sharma",
      customerEmail: "alice@example.com",
      customerPhone: "9988776655",
      deliveryAddress: "42 Marine Drive, Mumbai 400001",
      latitude: 18.9432,
      longitude: 72.8235,
      items: [{ productId: "aqp_pur_001", name: "AquaPure RO+UV Pro 12L", qty: 1, unitPrice: 16999 }],
      itemCount: 1,
      subtotal: 16999,
      discountAmount: 0,
      deliveryFee: 0,
      totalAmount: 16999,
      paymentMethod: "CASH_ON_DELIVERY",
      paymentStatus: "PENDING",
      orderStatus: "PLACED",
      emailStatus: "Not Configured",
      smsStatus: "Not Configured",
      createdAt: now,
      updatedAt: now,
    })
  );
  const bookingId = "SRV-20261218-501";
  await assertSucceeds(
    custDb.collection("serviceBookings").doc(bookingId).set({
      userId: CUSTOMER_A,
      bookingCode: bookingId,
      customerName: "Alice Sharma",
      customerPhone: "9988776655",
      customerEmail: "alice@example.com",
      serviceCategory: "Routine RO Service",
      purifierModel: "AquaPure RO+UV Pro 12L",
      preferredDate: "2026-12-22",
      address: "42 Marine Drive, Mumbai",
      latitude: 18.9432,
      longitude: 72.8235,
      notes: "Filter check",
      status: "REQUESTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  for (const db of [custDb, dealerDb, unverifiedAdminDb]) {
    // Product & wholesale CRUD blocked
    await assertFails(db.collection("products").doc("aqp_pur_new").set(validProductPayload()));
    await assertFails(db.collection("products").doc("aqp_pur_001").update({ customerPrice: 100, updatedAt: pastDate(1000) }));
    await assertFails(db.collection("products").doc("aqp_pur_001").delete());
    await assertFails(db.collection("dealerProducts").doc("aqp_pur_001").set(validDealerProductPayload()));
    await assertFails(db.collection("dealerProducts").doc("aqp_pur_001").delete());

    // Admin directory & collection listing blocked
    await assertFails(db.collection("customers").get());
    await assertFails(db.collection("dealers").get());
    await assertFails(db.collection("orders").get());
    await assertFails(db.collection("serviceBookings").get());
    await assertFails(db.collection("admins").get());
    await assertFails(db.collection("admins").doc("intruder").set({ role: "ADMIN" }));

    // Dealer approval/rejection & deletion blocked
    await assertFails(db.collection("dealers").doc(DEALER_UID).update({ status: "REJECTED", updatedAt: pastDate(1000) }));
    await assertFails(db.collection("dealers").doc(DEALER_UID).delete());

    // Order escalation & deletion blocked
    await assertFails(db.collection("orders").doc(orderId).update({ orderStatus: "CONFIRMED", paymentStatus: "PAID", updatedAt: pastDate(1000) }));
    await assertFails(db.collection("orders").doc(orderId).delete());

    // Service technician assignment, completion & deletion blocked
    await assertFails(db.collection("serviceBookings").doc(bookingId).update({ status: "ASSIGNED", technicianName: "Fake Tech", updatedAt: pastDate(1000) }));
    await assertFails(db.collection("serviceBookings").doc(bookingId).delete());
  }
});

test("Verified Admin can manage catalog, wholesale pricing, customers, dealers, orders, service bookings, and notifications", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const custDb = testEnv.authenticatedContext(CUSTOMER_A, { email: "alice@example.com", email_verified: true }).firestore();
  const dealerDb = testEnv.authenticatedContext(DEALER_UID, { email: "dealer@example.com", email_verified: true }).firestore();
  const now = pastDate(5000);

  // Create, edit, delete product & wholesale price
  await assertSucceeds(adminDb.collection("products").doc("aqp_admin_01").set(validProductPayload()));
  await assertSucceeds(adminDb.collection("dealerProducts").doc("aqp_admin_01").set(validDealerProductPayload("aqp_admin_01")));
  await assertSucceeds(
    adminDb.collection("products").doc("aqp_admin_01").update({
      customerPrice: 15999,
      stockQuantity: 40,
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    adminDb.collection("dealerProducts").doc("aqp_admin_01").update({
      wholesalePrice: 11200,
      updatedAt: pastDate(2000),
    })
  );

  // Seed customer, dealer, order, service booking
  await assertSucceeds(
    custDb.collection("customers").doc(CUSTOMER_A).set({
      userId: CUSTOMER_A,
      fullName: "Alice Sharma",
      email: "alice@example.com",
      phone: "9988776655",
      referralCode: "AQUAALICE1",
      referralCredits: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    dealerDb.collection("dealers").doc(DEALER_UID).set({
      userId: DEALER_UID,
      role: "DEALER",
      businessName: "HydroTrade Distributors",
      ownerName: "Vikram Patel",
      email: "dealer@example.com",
      phone: "9876543210",
      gstNumber: "27AABCH1234F1Z5",
      city: "Pune",
      address: "Plot 14, Industrial Estate, Pune",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  const orderId = "AQP-20261218-6001";
  await assertSucceeds(
    custDb.collection("orders").doc(orderId).set({
      userId: CUSTOMER_A,
      orderNumber: orderId,
      orderType: "CUSTOMER",
      customerName: "Alice Sharma",
      customerEmail: "alice@example.com",
      customerPhone: "9988776655",
      deliveryAddress: "42 Marine Drive, Mumbai 400001",
      latitude: 18.9432,
      longitude: 72.8235,
      items: [{ productId: "aqp_admin_01", name: "AquaPure RO+UV Pro 12L", qty: 1, unitPrice: 15999 }],
      itemCount: 1,
      subtotal: 15999,
      discountAmount: 0,
      deliveryFee: 0,
      totalAmount: 15999,
      paymentMethod: "CASH_ON_DELIVERY",
      paymentStatus: "PENDING",
      orderStatus: "PLACED",
      emailStatus: "Not Configured",
      smsStatus: "Not Configured",
      createdAt: now,
      updatedAt: now,
    })
  );
  const bookingId = "SRV-20261218-601";
  await assertSucceeds(
    custDb.collection("serviceBookings").doc(bookingId).set({
      userId: CUSTOMER_A,
      bookingCode: bookingId,
      customerName: "Alice Sharma",
      customerPhone: "9988776655",
      customerEmail: "alice@example.com",
      serviceCategory: "Installation",
      purifierModel: "AquaPure RO+UV Pro 12L",
      preferredDate: "2026-12-23",
      address: "42 Marine Drive, Mumbai",
      latitude: 18.9432,
      longitude: 72.8235,
      notes: "Wall mount",
      status: "REQUESTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can list all collections
  await assertSucceeds(adminDb.collection("customers").get());
  await assertSucceeds(adminDb.collection("dealers").get());
  await assertSucceeds(adminDb.collection("orders").get());
  await assertSucceeds(adminDb.collection("serviceBookings").get());

  // Admin updates dealer, order, service booking & pushes notification
  await assertSucceeds(
    adminDb.collection("dealers").doc(DEALER_UID).update({
      status: "APPROVED",
      adminNotes: "Verified by Admin",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("orders").doc(orderId).update({
      orderStatus: "SHIPPED",
      paymentStatus: "PAID",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("serviceBookings").doc(bookingId).update({
      status: "ASSIGNED",
      technicianName: "Rajesh Kumar",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("customers").doc(CUSTOMER_A).collection("notifications").doc("notif_admin_1").set({
      userId: CUSTOMER_A,
      title: "Order Shipped",
      body: "Your purifier is on the way.",
      type: "DELIVERY",
      referenceId: orderId,
      readFlag: false,
      createdAt: pastDate(1000),
    })
  );

  // Admin can delete product and wholesale record
  await assertSucceeds(adminDb.collection("products").doc("aqp_admin_01").delete());
  await assertSucceeds(adminDb.collection("dealerProducts").doc("aqp_admin_01").delete());
});


