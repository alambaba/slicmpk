const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_building_mgr";
const BOB_UID = "bob_other_mgr";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validBuildingProfile(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    buildingNumber: "9",
    buildingSubtitle: "Commercial Complex & Corporate Offices",
    currencyCode: "PKR",
    templateStyle: "EXECUTIVE_CLASSIC",
    accentTheme: "EMERALD_GOLD",
    showLogo: true,
    showSignatures: true,
    showKpiSummary: true,
    footerNote: "State Life Building Financial Statement",
    googleSheetUrl: "https://docs.google.com/spreadsheets/d/abc123/edit",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validUnitRecord(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    unitCode: "G-01",
    floor: "Ground",
    tenantName: "National Bank Branch",
    tenantContact: "+92-300-1234567",
    leaseRef: "SLB-2026-01",
    year: 2026,
    month: 11,
    rentBilled: 250000.0,
    rentCollected: 250000.0,
    utilityBilled: 45000.0,
    utilityRecovered: 40000.0,
    otherIncomeBilled: 15000.0,
    otherIncomeCollected: 15000.0,
    openingArrears: 10000.0,
    notes: "Generator recovery partial",
    source: "MANUAL",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMonthlyExpense(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    year: 2026,
    month: 11,
    category: "UTILITY_OUTFLOW",
    description: "Main Grid & Diesel Generator Fuel",
    amount: 180000.0,
    vendor: "K-Electric / Fuel Corp",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTaxRecord(uid, filingStatus = "DRAFT") {
  const ts = pastDate();
  return {
    userId: uid,
    fiscalYear: 2026,
    taxpayerName: "State Life Building Trust",
    taxIdNumber: "NTN-442190-1",
    taxRegime: "CORPORATE_PROPERTY",
    includeUtilityRecoveryInGross: false,
    statutoryRepairRatePercent: 20.0,
    taxRatePercent: 25.0,
    municipalPropertyTax: 120000.0,
    insuranceAndAdminDeduction: 85000.0,
    depreciationDeduction: 150000.0,
    otherAllowableDeductions: 25000.0,
    advanceTaxWithheld: 300000.0,
    filingStatus,
    filingReference: "",
    notes: "Annual return schedule",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/unit_records`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/unit_records`)
      .doc("rec_1")
      .set(validUnitRecord(ALICE_UID))
  );
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/building_profile`)
      .doc("default")
      .set(validBuildingProfile(ALICE_UID))
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's building data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection(`users/${ALICE_UID}/unit_records`)
      .doc("rec_1")
      .set(validUnitRecord(ALICE_UID));
    await db
      .collection(`users/${ALICE_UID}/building_profile`)
      .doc("default")
      .set(validBuildingProfile(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/unit_records`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/unit_records`).doc("rec_1").get()
  );
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/unit_records`)
      .doc("rec_1")
      .update({ rentCollected: 0, updatedAt: pastDate(100) })
  );
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/building_profile`)
      .doc("default")
      .get()
  );
});

test("Owner can create, list, partially update, and delete unit_records", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection(`users/${ALICE_UID}/unit_records`).doc("rec_1");

  await assertSucceeds(ref.set(validUnitRecord(ALICE_UID)));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/unit_records`).get());

  await assertSucceeds(
    ref.update({
      utilityRecovered: 45000.0,
      notes: "Cleared in full",
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field / @DocumentId 'id' injection
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/unit_records`)
      .doc("rec_2")
      .set({ ...validUnitRecord(ALICE_UID), id: "rec_2" })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    ref.update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Reject negative rent
  await assertFails(
    ref.update({
      rentBilled: -100,
      updatedAt: pastDate(100),
    })
  );

  // Reject future timestamp
  await assertFails(
    ref.update({
      notes: "Future spoof",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(ref.delete());
});

test("Owner can create and update building_profile and monthly_expenses", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb
    .collection(`users/${ALICE_UID}/building_profile`)
    .doc("default");
  await assertSucceeds(profileRef.set(validBuildingProfile(ALICE_UID)));
  await assertSucceeds(
    profileRef.update({
      buildingNumber: "11-A",
      templateStyle: "MODERN_MINIMAL",
      updatedAt: pastDate(500),
    })
  );

  const expRef = aliceDb
    .collection(`users/${ALICE_UID}/monthly_expenses`)
    .doc("exp_1");
  await assertSucceeds(expRef.set(validMonthlyExpense(ALICE_UID)));
  await assertSucceeds(
    expRef.update({
      amount: 195000.0,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(expRef.delete());
});

test("Tax records enforce terminal FILED lock and schema bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const taxRef = aliceDb
    .collection(`users/${ALICE_UID}/tax_records`)
    .doc("FY_2026");

  await assertSucceeds(taxRef.set(validTaxRecord(ALICE_UID, "DRAFT")));

  await assertSucceeds(
    taxRef.update({
      filingStatus: "FILED",
      filingReference: "FBR-2026-9910",
      updatedAt: pastDate(500),
    })
  );

  // Once FILED, further updates and deletes are blocked
  await assertFails(
    taxRef.update({
      taxRatePercent: 5.0,
      updatedAt: pastDate(200),
    })
  );
  await assertFails(taxRef.delete());
});
