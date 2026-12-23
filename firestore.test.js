const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "eblbablu21@gmail.com";
const ADMIN_UID = "admin_uid_1";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_1";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProduct(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    title: "Blush Garden Bouquet",
    description: "Hand-tied blush roses, peonies, and eucalyptus wrapped in linen.",
    category: "BOUQUET",
    priceCents: 6800,
    imageKey: "bouquet_hero",
    available: true,
    featured: true,
    stemCount: 18,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validCartItem(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    productId: "prod_1",
    title: "Blush Garden Bouquet",
    category: "BOUQUET",
    unitPriceCents: 6800,
    quantity: 1,
    imageKey: "bouquet_hero",
    giftNote: "Happy Anniversary!",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validOrder(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    customerEmail: "alice@example.com",
    recipientName: "Alice Mercer",
    phone: "+15551234567",
    streetAddress: "142 Blossom Lane",
    apartment: "Apt 4B",
    city: "Portland",
    postalCode: "97205",
    deliveryDateLabel: "Tomorrow",
    deliveryNotes: "Leave on covered porch",
    paymentMethod: "ONLINE_CARD",
    status: "PENDING",
    subtotalCents: 6800,
    deliveryFeeCents: 800,
    totalCents: 7600,
    itemCount: 1,
    items: [
      {
        title: "Blush Garden Bouquet",
        category: "BOUQUET",
        quantity: 1,
        unitPriceCents: 6800,
        imageKey: "bouquet_hero",
        giftNote: "Happy Anniversary!",
      },
    ],
    createdAt: now,
    updatedAt: now,
    ...overrides,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("products").get());
  await assertFails(db.collection("orders").get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("products").doc("p1").set(validProduct()));
});

test("Products: verified admin can CRUD; customer can only read; spoofed admin denied", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();

  // Admin create succeeds
  await assertSucceeds(adminDb.collection("products").doc("prod_1").set(validProduct()));

  // Spoofed unverified email rejected
  await assertFails(spoofDb.collection("products").doc("prod_2").set(validProduct()));

  // Customer read succeeds, write fails
  await assertSucceeds(aliceDb.collection("products").get());
  await assertSucceeds(aliceDb.collection("products").doc("prod_1").get());
  await assertFails(aliceDb.collection("products").doc("prod_3").set(validProduct()));
  await assertFails(
    aliceDb.collection("products").doc("prod_1").update({ priceCents: 100, updatedAt: new Date(Date.now() - 500) })
  );

  // Admin partial update preserves createdAt
  await assertSucceeds(
    adminDb.collection("products").doc("prod_1").update({
      priceCents: 7500,
      available: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp and extra id field
  await assertFails(
    adminDb.collection("products").doc("prod_future").set(
      validProduct({ createdAt: new Date(Date.now() + 60000), updatedAt: new Date(Date.now() + 60000) })
    )
  );
  await assertFails(
    adminDb.collection("products").doc("prod_id_field").set(validProduct({ id: "prod_id_field" }))
  );

  // Admin delete succeeds
  await assertSucceeds(adminDb.collection("products").doc("prod_1").delete());
});

test("Cart: owner-isolated read/write/update/delete; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").doc("item_1").set(validCartItem())
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").doc("item_1").update({
      quantity: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject price tampering via cart update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").doc("item_1").update({
      unitPriceCents: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cart").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cart").doc("item_1").delete()
  );
});

test("Orders: owner creates PENDING & queries own; cross-user denied; admin updates status", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // Reject creating pre-approved order or tampered total
  await assertFails(
    aliceDb.collection("orders").doc("ord_bad_status").set(validOrder(ALICE_UID, { status: "DELIVERED" }))
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_bad_total").set(validOrder(ALICE_UID, { totalCents: 100 }))
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_spoof_uid").set(validOrder(BOB_UID))
  );

  // Valid customer order create
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").set(validOrder(ALICE_UID))
  );

  // Filtered query matching repository succeeds; unfiltered fails for customer
  await assertSucceeds(
    aliceDb.collection("orders").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("orders").get());

  // Cross-user get and cancel denied
  await assertFails(bobDb.collection("orders").doc("ord_1").get());
  await assertFails(
    bobDb.collection("orders").doc("ord_1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can list all orders and transition status
  await assertSucceeds(adminDb.collection("orders").get());
  await assertSucceeds(
    adminDb.collection("orders").doc("ord_1").update({
      status: "PREPARING",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Customer cannot cancel once PREPARING
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("User profile: owner-isolated with no role escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Mercer",
      email: "alice@example.com",
      phone: "+15551234567",
      streetAddress: "142 Blossom Lane",
      city: "Portland",
      postalCode: "97205",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});
