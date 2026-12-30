const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shop_1";
const BOB_UID = "bob_shop_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated users cannot read or write any shop data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("shop").doc("profile").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bills").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("udhar_customers").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").set({
      userId: ALICE_UID,
      name: "Sugar",
      unit: "KG",
      sellingPrice: 44.0,
      stockQty: 50.0,
      lowStockAt: 5.0,
      favorite: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Shop profile: owner create, partial update, reject cross-user and extra keys", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const profileRef = aliceDb.collection("users").doc(ALICE_UID).collection("shop").doc("profile");
  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      shopName: "Sharma Kirana Store",
      phone: "9876543210",
      address: "Main Bazaar",
      gstNumber: "",
      upiId: "sharma@upi",
      upiVerified: false,
      billPrefix: "KB",
      nextBillSeq: 1,
      receiptFooter: "Thank you! Visit again.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    profileRef.update({
      upiVerified: true,
      nextBillSeq: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject cross-user read & write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("shop").doc("profile").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("shop").doc("profile").update({
      shopName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject delete & ghost field & future timestamp
  await assertFails(profileRef.delete());
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    profileRef.update({
      shopName: "Future Shop",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Products: owner CRUD with PACK & KG units, reject invalid unit and id field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const productsCol = aliceDb.collection("users").doc(ALICE_UID).collection("products");
  await assertSucceeds(
    productsCol.doc("prod_1").set({
      userId: ALICE_UID,
      name: "Aashirvaad Atta 5kg",
      barcode: "8901725121211",
      category: "Grains & Atta",
      unit: "PACK",
      sellingPrice: 245.0,
      stockQty: 20.0,
      lowStockAt: 5.0,
      favorite: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List works cleanly on user-scoped subcollection
  await assertSucceeds(productsCol.get());

  // Partial update preserves createdAt
  await assertSucceeds(
    productsCol.doc("prod_1").update({
      stockQty: 19.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId `id` field in map payload
  await assertFails(
    productsCol.doc("prod_2").set({
      id: "prod_2",
      userId: ALICE_UID,
      name: "Invalid",
      unit: "KG",
      sellingPrice: 60.0,
      stockQty: 10.0,
      lowStockAt: 2.0,
      favorite: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid unit and negative price
  await assertFails(
    productsCol.doc("prod_3").set({
      userId: ALICE_UID,
      name: "Bad Unit",
      unit: "LITER",
      sellingPrice: 50.0,
      stockQty: 10.0,
      lowStockAt: 2.0,
      favorite: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    productsCol.doc("prod_1").update({
      sellingPrice: -5.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user list
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());
});

test("Bills: create COMPLETED, void once (terminal lock), reject modifying voided bill", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const billRef = aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_1");

  await assertSucceeds(
    billRef.set({
      userId: ALICE_UID,
      billNumber: "KB-0001",
      items: [
        {
          productId: "prod_1",
          name: "Sugar",
          unit: "KG",
          unitPrice: 44.0,
          quantity: 0.5,
          lineTotal: 22.0,
        },
      ],
      subtotal: 22.0,
      discount: 0.0,
      totalAmount: 22.0,
      paymentMethod: "UPI",
      cashTendered: 0.0,
      customerName: "Ramesh",
      customerPhone: "9876543210",
      note: "",
      dateKey: "2026-12-26",
      status: "COMPLETED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Empty items rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_empty").set({
      userId: ALICE_UID,
      billNumber: "KB-0002",
      items: [],
      subtotal: 0.0,
      discount: 0.0,
      totalAmount: 0.0,
      paymentMethod: "CASH",
      cashTendered: 0.0,
      dateKey: "2026-12-26",
      status: "COMPLETED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Void transitions COMPLETED -> VOIDED
  await assertSucceeds(
    billRef.update({
      status: "VOIDED",
      note: "Returned by customer",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot modify a VOIDED bill again
  await assertFails(
    billRef.update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Udhar customers and immutable ledger entries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const custRef = aliceDb.collection("users").doc(ALICE_UID).collection("udhar_customers").doc("cust_1");
  await assertSucceeds(
    custRef.set({
      userId: ALICE_UID,
      name: "Suresh Ji",
      phone: "9811122233",
      totalDue: 250.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  const entryRef = aliceDb.collection("users").doc(ALICE_UID).collection("udhar_entries").doc("entry_1");
  await assertSucceeds(
    entryRef.set({
      userId: ALICE_UID,
      customerId: "cust_1",
      customerName: "Suresh Ji",
      customerPhone: "9811122233",
      entryType: "CREDIT",
      paymentMode: "BILL",
      amount: 250.0,
      note: "Monthly ration",
      billNumber: "KB-0005",
      dateKey: "2026-12-26",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Ledger entries are append-only (no update)
  await assertFails(
    entryRef.update({
      amount: 10.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
