const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_01";
const ADMIN_EMAIL = "kureshisaad633@gmail.com";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("products").get());
  await assertFails(db.collection("shop_settings").doc("default").get());
  await assertFails(db.collection("orders").get());
  await assertFails(
    db.collection("orders").doc("ord_1").set({ userId: ALICE_UID })
  );
});

test("Products: signed-in customer can read; only verified admin can write", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofDb = spoofedAdminContext().firestore();
  const ts = pastDate(5000);

  const productPayload = {
    name: "Fresh Skinless Curry Cut",
    category: "Curry Cuts",
    description: "Tender bone-in daily cut",
    ratePerKg: 240,
    imageKey: "curry",
    defaultCut: "Medium Curry Cut",
    minWeightGrams: 250,
    available: true,
    customProduct: false,
    tag: "Bestseller",
    createdAt: ts,
    updatedAt: ts,
  };

  // Spoofed unverified admin email rejected
  await assertFails(
    spoofDb.collection("products").doc("prod_1").set(productPayload)
  );
  // Customer rejected
  await assertFails(
    aliceDb.collection("products").doc("prod_1").set(productPayload)
  );
  // Verified admin succeeds
  await assertSucceeds(
    adminDb.collection("products").doc("prod_1").set(productPayload)
  );
  // Customer can read & list products
  await assertSucceeds(aliceDb.collection("products").doc("prod_1").get());
  await assertSucceeds(aliceDb.collection("products").get());
  // Admin can update ratePerKg preserving createdAt
  await assertSucceeds(
    adminDb.collection("products").doc("prod_1").update({
      ratePerKg: 255,
      updatedAt: pastDate(1000),
    })
  );
  // Reject immutable createdAt mutation
  await assertFails(
    adminDb.collection("products").doc("prod_1").update({
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  // Reject extra @DocumentId field 'id'
  await assertFails(
    adminDb.collection("products").doc("prod_2").set({
      id: "prod_2",
      ...productPayload,
    })
  );
});

test("Shop settings: signed-in can get 'default'; only admin can write; list blocked", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  const settingsPayload = {
    businessName: "KADRI CHICKEN SUPPLIER",
    tagline: "Fresh Halal Poultry",
    ownerPhone: "9876543210",
    upiId: "kadrichicken@upi",
    upiAccountName: "Kadri Chicken Supplier",
    upiNote: "Share UTR after payment",
    deliveryWindow: "1:00 PM - 5:00 PM",
    serviceArea: "All Over Ahmedabad",
    freeDeliveryAbove: 500,
    deliveryCharge: 40,
    dailyRateNotice: "Fresh daily rates",
    updatedAt: pastDate(2000),
  };

  await assertFails(
    aliceDb.collection("shop_settings").doc("default").set(settingsPayload)
  );
  await assertSucceeds(
    adminDb.collection("shop_settings").doc("default").set(settingsPayload)
  );
  await assertSucceeds(
    aliceDb.collection("shop_settings").doc("default").get()
  );
  await assertFails(aliceDb.collection("shop_settings").get());
  await assertFails(
    adminDb.collection("shop_settings").doc("default").delete()
  );
});

test("Orders: strict ownership, customer cancel-only PENDING, admin full fulfillment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = adminContext().firestore();
  const ts = pastDate(5000);

  const orderPayload = {
    userId: ALICE_UID,
    orderCode: "KCS-1001",
    customerName: "Alice Patel",
    customerPhone: "9876543210",
    area: "Navrangpura",
    address: "B-204, Royal Residency, Navrangpura",
    deliverySlot: "1:00 PM – 2:30 PM",
    paymentMethod: "UPI",
    paymentStatus: "Verify Pending",
    upiRef: "123456789012",
    itemsSummary: "Curry Cut — 1 kg = ₹240",
    totalWeightGrams: 1000,
    subtotal: 240,
    deliveryFee: 40,
    totalAmount: 280,
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  };

  // Alice cannot spoof userId
  await assertFails(
    aliceDb.collection("orders").doc("ord_spoof").set({
      ...orderPayload,
      userId: BOB_UID,
    })
  );
  // Alice cannot self-mark Paid on create
  await assertFails(
    aliceDb.collection("orders").doc("ord_paid").set({
      ...orderPayload,
      paymentStatus: "Paid",
    })
  );
  // Alice creates valid order
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").set(orderPayload)
  );
  // Filtered query for Alice succeeds; unfiltered query fails for Alice
  await assertSucceeds(
    aliceDb.collection("orders").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("orders").get());

  // Bob cannot read or mutate Alice's order
  await assertFails(bobDb.collection("orders").doc("ord_1").get());
  await assertFails(
    bobDb.collection("orders").doc("ord_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(1000),
    })
  );

  // Alice cannot mark her order DELIVERED or Paid
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "DELIVERED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      paymentStatus: "Paid",
      updatedAt: pastDate(1000),
    })
  );

  // Admin can list all orders and update status, paymentStatus, adminNotes
  await assertSucceeds(adminDb.collection("orders").get());
  await assertSucceeds(
    adminDb.collection("orders").doc("ord_1").update({
      status: "CONFIRMED",
      paymentStatus: "Paid",
      adminNotes: "Dispatched at 1:15 PM",
      updatedAt: pastDate(1000),
    })
  );

  // Once CONFIRMED, Alice can no longer cancel
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    adminDb.collection("orders").doc("ord_1").update({
      status: "PREPARING",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Admins collection is never client-writable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = adminContext().firestore();
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({ enabled: true })
  );
  await assertFails(
    adminDb.collection("admins").doc(BOB_UID).set({ enabled: true })
  );
  await assertFails(aliceDb.collection("admins").get());
});
