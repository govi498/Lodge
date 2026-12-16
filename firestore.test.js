const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_hotel_owner";
const BOB_UID = "bob_other_owner";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSettingsPayload(uid, now) {
  return {
    userId: uid,
    lodgeName: "Hotel Orange",
    tagline: "Boutique Lodge & Hospitality",
    address: "MG Road, City Center",
    phone: "+91 9876543210",
    email: "desk@hotelorange.com",
    taxRegistrationNumber: "27AABCH1234F1Z5",
    currencySymbol: "₹",
    invoicePrefix: "HO-",
    nextInvoiceNumber: 1001,
    autoTaxMode: "AUTO_SLAB",
    autoCgstPercent: 6.0,
    autoSgstPercent: 6.0,
    autoServiceChargePercent: 0.0,
    footerNote: "Thank you for staying at Hotel Orange!",
    createdAt: now,
    updatedAt: now,
  };
}

function validInvoicePayload(uid, now) {
  return {
    userId: uid,
    invoiceNumber: "HO-1001",
    guestName: "Aarav Sharma",
    guestPhone: "+91 9822011223",
    guestEmail: "aarav@example.com",
    guestTaxId: "",
    roomNumber: "204",
    roomType: "Deluxe Room",
    checkInDateMillis: 1765843200000,
    checkOutDateMillis: 1766016000000,
    nights: 2,
    items: [
      {
        description: "Deluxe Room Tariff (2 nights)",
        category: "ROOM",
        quantity: 2.0,
        unitPrice: 2500.0,
        total: 5000.0,
      },
      {
        description: "Morning Breakfast",
        category: "FOOD",
        quantity: 2.0,
        unitPrice: 250.0,
        total: 500.0,
      },
    ],
    subtotal: 5500.0,
    discountPercent: 0.0,
    discountAmount: 0.0,
    taxableAmount: 5500.0,
    taxMode: "MANUAL",
    taxInclusive: false,
    taxLines: [
      { label: "CGST", ratePercent: 6.0, amount: 330.0, manualAmountMode: false },
      { label: "SGST", ratePercent: 6.0, amount: 330.0, manualAmountMode: false },
    ],
    totalTaxAmount: 660.0,
    grandTotal: 6160.0,
    amountPaid: 6160.0,
    paymentStatus: "PAID",
    paymentMethod: "UPI",
    notes: "Late checkout complimentary",
    lodgeNameSnapshot: "Hotel Orange",
    lodgeAddressSnapshot: "MG Road, City Center",
    lodgePhoneSnapshot: "+91 9876543210",
    lodgeTaxIdSnapshot: "27AABCH1234F1Z5",
    currencySymbol: "₹",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated access is denied for settings and invoices", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("invoices").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("lodge").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").set(validInvoicePayload(ALICE_UID, past))
  );
});

test("Owner can create, read, update, list, and delete LodgeSettings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const settingsRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("lodge");
  await assertSucceeds(settingsRef.set(validSettingsPayload(ALICE_UID, created)));
  await assertSucceeds(settingsRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("settings").get());

  await assertSucceeds(
    settingsRef.update({
      autoTaxMode: "AUTO_FIXED",
      autoCgstPercent: 9.0,
      autoSgstPercent: 9.0,
      nextInvoiceNumber: 1002,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    settingsRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can create, update, list, and delete Invoices with Kotlin-aligned payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const invRef = aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1001");

  await assertSucceeds(invRef.set(validInvoicePayload(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("invoices").get());

  // Partial update marking invoice status or manual tax update
  await assertSucceeds(
    invRef.update({
      paymentStatus: "PARTIAL",
      amountPaid: 3000.0,
      taxMode: "MANUAL",
      totalTaxAmount: 500.0,
      grandTotal: 6000.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / @DocumentId 'id' inside payload
  const badPayload = validInvoicePayload(ALICE_UID, created);
  badPayload.id = "inv_1002";
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1002").set(badPayload)
  );

  // Reject future tampered timestamp
  await assertFails(
    invRef.update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject empty items array
  const emptyItemsPayload = validInvoicePayload(ALICE_UID, created);
  emptyItemsPayload.items = [];
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_empty").set(emptyItemsPayload)
  );

  await assertSucceeds(invRef.delete());
});

test("Cross-user isolation blocks Bob from reading or writing Alice's invoices and settings", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("settings").doc("lodge").set(validSettingsPayload(ALICE_UID, past));
    await db.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").set(validInvoicePayload(ALICE_UID, past));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("invoices").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").update({ guestName: "Hijacked" }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("lodge").get());
});
