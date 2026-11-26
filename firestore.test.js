const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated users cannot read or write any LifeOS collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("t1")
      .set({
        userId: ALICE_UID,
        title: "Unauthorized task",
        category: "CAREER",
        priority: "HIGH",
        status: "TODO",
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("User profile: owner CRUD succeeds, shadow fields & cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Chamal Bandara",
      email: "chamal@example.com",
      baseCurrency: "GBP",
      darkMode: true,
      careerWeight: 20,
      educationWeight: 20,
      productivityWeight: 15,
      financeWeight: 15,
      workWeight: 10,
      sleepWeight: 10,
      goalsWeight: 10,
      dailyWorkTargetMinutes: 480,
      dailySleepTargetMinutes: 450,
      emergencyFundTarget: 6000,
      savingsTarget: 15000,
      investmentTarget: 25000,
      wealthTarget: 250000,
      fiTargetDate: "2035-12-31",
      quietHoursEnabled: false,
      hiddenWidgets: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkMode: false,
      baseCurrency: "USD",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(1000),
    })
  );

  // Listing root users collection is forbidden
  await assertFails(aliceDb.collection("users").get());

  // Shadow/ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Productivity collections (tasks, workSessions, sleepRecords, shoppingItems, travelPlans)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  const updated = pastDate(1000);

  // Tasks
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Complete Kubernetes security lab",
      description: "Practice RBAC and network policies",
      category: "CAREER",
      priority: "HIGH",
      status: "TODO",
      dueDateMs: Date.now() + 86400000,
      recurrence: "NONE",
      reminderEnabled: true,
      calendarSynced: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      status: "DONE",
      updatedAt: updated,
    })
  );
  // Reject @DocumentId "id" key in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set({
      id: "task_2",
      userId: ALICE_UID,
      title: "Bad payload with id",
      category: "WORK",
      priority: "LOW",
      status: "TODO",
      createdAt: created,
      updatedAt: created,
    })
  );
  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_3").set({
      userId: ALICE_UID,
      title: "Future timestamp",
      category: "WORK",
      priority: "LOW",
      status: "TODO",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );

  // Work Sessions
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workSessions").doc("ws_1").set({
      userId: ALICE_UID,
      title: "Deep Work - Terraform",
      category: "DevSecOps",
      startTimeMs: Date.now() - 3600000,
      endTimeMs: Date.now(),
      durationMinutes: 60,
      breakMinutes: 5,
      notes: "Completed IAM modules",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Sleep Records
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sleepRecords").doc("sl_1").set({
      userId: ALICE_UID,
      dateLabel: "2026-11-25",
      bedtimeMs: Date.now() - 28800000,
      wakeTimeMs: Date.now(),
      durationMinutes: 465,
      qualityRating: 4,
      notes: "Restful sleep",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Shopping Items
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shoppingItems").doc("sh_1").set({
      userId: ALICE_UID,
      name: "USB-C Dock",
      category: "TECHNOLOGY",
      priority: "MEDIUM",
      quantity: 1,
      estimatedPrice: 65.0,
      actualPrice: 0.0,
      currency: "GBP",
      purchased: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Travel Plans
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("travelPlans").doc("tr_1").set({
      userId: ALICE_UID,
      destination: "Edinburgh",
      departureDateMs: Date.now() + 864000000,
      returnDateMs: Date.now() + 1036800000,
      transport: "LNER Train",
      accommodation: "Old Town Hotel",
      budget: 450,
      actualSpent: 120,
      currency: "GBP",
      packingNotes: "Passport, jacket, charger",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Career, Education, Life Goals, Finance, Net Worth, Investments, Jobs, Visa & Notifications", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  const updated = pastDate(1000);

  // Career Goal & Skill
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("careerGoals").doc("cg_1").set({
      userId: ALICE_UID,
      title: "Land UK DevSecOps Role",
      targetRole: "DevSecOps Engineer",
      horizon: "SHORT",
      domain: "DevSecOps",
      progressPercent: 45,
      certificationTarget: "AWS Security Specialty",
      projectTarget: "Zero-Trust K8s Pipeline",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("careerSkills").doc("cs_1").set({
      userId: ALICE_UID,
      name: "Kubernetes & Helm",
      targetRole: "DevSecOps Engineer",
      dimension: "CLOUD",
      currentProficiency: 70,
      targetProficiency: 90,
      status: "LEARNING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Course
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("courses").doc("co_1").set({
      userId: ALICE_UID,
      title: "CKS Security Specialist Prep",
      provider: "KodeKloud",
      url: "https://kodekloud.com",
      status: "IN_PROGRESS",
      completedLessons: 12,
      totalLessons: 40,
      studyHoursLogged: 14.5,
      weeklyTargetHours: 6,
      certified: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Life Goal
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lifeGoals").doc("lg_1").set({
      userId: ALICE_UID,
      title: "Become a Senior DevSecOps Engineer",
      category: "CAREER",
      level: "LONG_TERM",
      priority: "HIGH",
      progressPercent: 35,
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Finance Transaction
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      txType: "EXPENSE",
      title: "Monthly Rent",
      category: "Housing",
      amount: 950.0,
      currency: "GBP",
      dateMs: Date.now(),
      recurring: true,
      subscription: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Net Worth Item
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("netWorthItems").doc("nw_1").set({
      userId: ALICE_UID,
      itemType: "ASSET",
      name: "UK Cash ISA",
      category: "Savings",
      amount: 8500.0,
      currency: "GBP",
      recordedDateMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Investment Holding (CSE Sri Lanka)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("investments").doc("inv_1").set({
      userId: ALICE_UID,
      companyName: "John Keells Holdings",
      stockName: "JKH.N0000",
      ticker: "JKH",
      exchange: "CSE",
      purchaseDateMs: Date.now() - 864000000,
      shares: 500,
      averageBuyPrice: 185.0,
      currentPrice: 204.5,
      priceSource: "MANUAL",
      transactionFees: 1200,
      dividendsReceived: 2500,
      realisedPnl: 0,
      currency: "LKR",
      priceUpdatedAtMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("investments").doc("inv_1").update({
      currentPrice: 210.0,
      priceUpdatedAtMs: Date.now(),
      updatedAt: updated,
    })
  );

  // Job Application
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("jobApplications").doc("job_1").set({
      userId: ALICE_UID,
      jobTitle: "Junior DevSecOps Engineer",
      company: "Monzo",
      category: "DevSecOps Engineer",
      location: "London, UK",
      workMode: "HYBRID",
      salaryText: "£55,000 - £65,000",
      stage: "SUBMITTED",
      verified: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // UK Visa Record
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("visaRecords").doc("visa_main").set({
      userId: ALICE_UID,
      visaType: "UK Graduate Route (PSW)",
      issueDateMs: Date.now() - 31536000000,
      expiryDateMs: Date.now() + 31536000000,
      passportExpiryMs: Date.now() + 94608000000,
      alertDaysCsv: "180,120,90,60,30,14,7",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Notification
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
      userId: ALICE_UID,
      title: "Visa Check-In",
      body: "Review Skilled Worker sponsorship options",
      category: "Visa",
      read: false,
      priority: "HIGH",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation checks
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("visaRecords").doc("visa_main").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("investments").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
});
