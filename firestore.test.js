const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_agent_01";
const BOB_UID = "bob_agent_02";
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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users cannot access any agent data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("policies").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("documents").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("reminders").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("audit_events").get());
});

test("Agent profile create, partial update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav Mehta",
      email: "aarav@example.com",
      mobile: "9876543210",
      agentCode: "ADV-2041",
      branchName: "Pune Camp",
      leadDaysCsv: "15,7,3,0",
      overdueFollowUpEnabled: true,
      notificationsEnabled: true,
      privacyConsentAccepted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Aarav R. Mehta",
      leadDaysCsv: "15,7,3,1,0",
      updatedAt: pastDate(1000),
    })
  );

  // Reject cross-user read and write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hack", updatedAt: pastDate(500) }));

  // Reject listing /users root collection
  await assertFails(aliceDb.collection("users").get());

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Customer CRUD, @DocumentId id-key rejection, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      fullName: "Priya Sharma",
      dob: "1990-05-14",
      mobile: "9820011223",
      email: "priya@example.com",
      address: "Kothrud, Pune",
      notes: "Prefers evening calls",
      consentCaptured: true,
      consentNotes: "Verbal consent recorded",
      preferredContactMode: "CALL",
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // List subcollection succeeds for owner, fails for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").get());

  // Reject redundant `id` key in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_bad").set({
      id: "cust_bad",
      userId: ALICE_UID,
      fullName: "Bad Payload",
      consentCaptured: false,
      preferredContactMode: "CALL",
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update succeeds; mutating createdAt fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").update({
      archived: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").update({
      createdAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_future").set({
      userId: ALICE_UID,
      fullName: "Future Time",
      consentCaptured: false,
      preferredContactMode: "SMS",
      archived: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Policies require existing parent customer and enforce schema bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  // Seed customer first
  await aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
    userId: ALICE_UID,
    fullName: "Rohan Joshi",
    consentCaptured: true,
    preferredContactMode: "CALL",
    archived: false,
    createdAt: ts,
    updatedAt: ts,
  });

  // Orphan policy referencing nonexistent customer fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("policies").doc("pol_orphan").set({
      userId: ALICE_UID,
      customerId: "cust_missing",
      customerNameSnapshot: "Ghost",
      policyNumber: "123456789",
      planName: "Endowment Plan",
      sumAssured: 500000,
      premiumAmount: 24000,
      frequency: "YEARLY",
      policyTermYears: 20,
      premiumPayingTermYears: 20,
      status: "IN_FORCE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid policy succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("policies").doc("pol_1").set({
      userId: ALICE_UID,
      customerId: "cust_1",
      customerNameSnapshot: "Rohan Joshi",
      policyNumber: "812345678",
      planName: "Jeevan Labh",
      planNumber: "936",
      sumAssured: 1000000,
      premiumAmount: 45200,
      frequency: "YEARLY",
      commencementDate: "2023-01-15",
      nextDueDate: "2027-01-15",
      policyTermYears: 21,
      premiumPayingTermYears: 15,
      maturityDate: "2044-01-15",
      status: "UNVERIFIED",
      nomineeName: "Meera Joshi",
      nomineeRelation: "Spouse",
      unverifiedFieldsCsv: "status",
      notes: "Entered from policy bond",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Negative premium fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("policies").doc("pol_bad").set({
      userId: ALICE_UID,
      customerId: "cust_1",
      customerNameSnapshot: "Rohan Joshi",
      policyNumber: "999999999",
      planName: "Test Plan",
      sumAssured: 100000,
      premiumAmount: -500,
      frequency: "YEARLY",
      policyTermYears: 10,
      premiumPayingTermYears: 10,
      status: "UNVERIFIED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-agent read fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("policies").doc("pol_1").get());
});

test("Documents, Reminders, and append-only Audit Events enforce isolation and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_1").set({
      userId: ALICE_UID,
      customerId: "",
      policyId: "",
      docType: "PROPOSAL_FORM",
      fileName: "proposal_scan_01.jpg",
      mimeType: "image/jpeg",
      localVaultPath: "vault/alice_agent_01/doc_1.jpg",
      sha256Checksum: "abc123",
      ocrStatus: "EXTRACTED_PENDING_REVIEW",
      ocrSummary: "Policy No: 812345678",
      uncertainFieldsCsv: "premiumAmount",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set({
      userId: ALICE_UID,
      customerId: "cust_1",
      policyId: "pol_1",
      customerNameSnapshot: "Rohan Joshi",
      policyNumberSnapshot: "812345678",
      title: "Premium due in 7 days",
      reminderType: "PREMIUM_DUE",
      dueDate: "2027-01-15",
      leadDaysBefore: 7,
      status: "PENDING",
      postponedUntil: "",
      followUpNote: "",
      notificationScheduled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").update({
      status: "COMPLETED",
      followUpNote: "Called client; awaiting receipt confirmation",
      updatedAt: pastDate(500),
    })
  );

  // Audit event create succeeds, update fails, delete by owner succeeds (right-to-erasure)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_events").doc("evt_1").set({
      userId: ALICE_UID,
      eventType: "POLICY_CREATED",
      entityType: "POLICY",
      entityId: "pol_1",
      summary: "Created policy 812345678",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_events").doc("evt_1").update({
      summary: "Tampered",
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("audit_events").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("audit_events").doc("evt_1").delete());
});

test("Phase 2: Leads, Tasks, Message Templates/Logs, and Premium Payments enforce isolation and schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  // Customer & policy prerequisite for payment test
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_p2").set({
      userId: ALICE_UID,
      fullName: "Neha Kulkarni",
      anniversaryDate: "2018-11-22",
      consentCaptured: true,
      whatsappOptIn: true,
      smsOptIn: false,
      optedOutAll: false,
      preferredContactMode: "CALL",
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("policies").doc("pol_p2").set({
      userId: ALICE_UID,
      customerId: "cust_p2",
      customerNameSnapshot: "Neha Kulkarni",
      policyNumber: "700112233",
      planName: "Jeevan Umang",
      sumAssured: 1500000,
      premiumAmount: 62000,
      frequency: "YEARLY",
      policyTermYears: 30,
      premiumPayingTermYears: 15,
      status: "IN_FORCE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Lead CRUD & invalid stage rejection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("leads").doc("lead_1").set({
      userId: ALICE_UID,
      fullName: "Vikram Desai",
      mobile: "9811122233",
      source: "Referral",
      stage: "INTERESTED",
      priority: "HIGH",
      nextFollowUpDate: "2027-01-10",
      assignedAgentName: "Aarav Mehta",
      notes: "Asked for retirement illustration",
      interactionHistory: "",
      convertedCustomerId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("leads").doc("lead_bad").set({
      userId: ALICE_UID,
      fullName: "Bad Stage",
      stage: "RANDOM_STAGE",
      priority: "HIGH",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("leads").get());

  // Task CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      customerId: "cust_p2",
      policyId: "pol_p2",
      title: "Collect signed proposal form",
      taskType: "DOCUMENT_COLLECTION",
      dueDate: "2027-01-05",
      priority: "URGENT",
      repeatSchedule: "NONE",
      notes: "Visit office after 4 PM",
      status: "PENDING",
      completedAtIso: "",
      notificationScheduled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());

  // Message template & log
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("message_templates").doc("tpl_1").set({
      userId: ALICE_UID,
      title: "Premium Reminder",
      category: "PREMIUM_REMINDER",
      channel: "WHATSAPP",
      body: "Dear {{name}}, reminder for policy {{policyNo}}.",
      dltTemplateId: "",
      promotional: false,
      approved: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("message_logs").doc("log_1").set({
      userId: ALICE_UID,
      customerId: "cust_p2",
      customerNameSnapshot: "Neha Kulkarni",
      policyNumberSnapshot: "700112233",
      channel: "WHATSAPP",
      templateTitle: "Premium Reminder",
      bodyPreview: "Dear Neha Kulkarni, reminder for policy 700112233.",
      consentVerified: true,
      status: "QUEUED",
      statusNote: "Official API provider not configured yet",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Cannot mutate consentVerified retroactively
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("message_logs").doc("log_1").update({
      consentVerified: false,
      updatedAt: pastDate(500),
    })
  );

  // Confirmed premium payment requires existing policy and positive amount
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("premium_payments").doc("pay_1").set({
      userId: ALICE_UID,
      customerId: "cust_p2",
      policyId: "pol_p2",
      customerNameSnapshot: "Neha Kulkarni",
      policyNumberSnapshot: "700112233",
      amountPaid: 62000,
      paidDate: "2026-12-20",
      receiptNumber: "RCPT-90812",
      paymentMode: "UPI",
      notes: "Receipt verified by agent",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("premium_payments").doc("pay_orphan").set({
      userId: ALICE_UID,
      customerId: "cust_p2",
      policyId: "missing_policy",
      amountPaid: 5000,
      paidDate: "2026-12-20",
      paymentMode: "UPI",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("premium_payments").doc("pay_zero").set({
      userId: ALICE_UID,
      customerId: "cust_p2",
      policyId: "pol_p2",
      amountPaid: 0,
      paidDate: "2026-12-20",
      paymentMode: "UPI",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("premium_payments").get());
});

test("Phase 3: Family groups, servicing cases, commissions, and append-only AI logs enforce isolation and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_fam_1").set({
      userId: ALICE_UID,
      fullName: "Arjun Verma",
      consentCaptured: true,
      preferredContactMode: "CALL",
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Family group requires existing head customer
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("family_groups").doc("fam_orphan").set({
      userId: ALICE_UID,
      familyName: "Ghost Family",
      headCustomerId: "cust_missing",
      authorizationConfirmed: true,
      sensitiveDataRestricted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("family_groups").doc("fam_1").set({
      userId: ALICE_UID,
      familyName: "Verma Household",
      headCustomerId: "cust_fam_1",
      memberCustomerIdsCsv: "cust_fam_1",
      memberLabelsCsv: "Head: Arjun Verma",
      authorizationConfirmed: true,
      sensitiveDataRestricted: true,
      followUpNotes: "Annual family review in March",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("family_groups").get());

  // Servicing case
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("servicing_cases").doc("case_1").set({
      userId: ALICE_UID,
      customerId: "cust_fam_1",
      policyId: "",
      customerNameSnapshot: "Arjun Verma",
      policyNumberSnapshot: "812345678",
      caseType: "MEDICAL",
      status: "WAITING_DOCS",
      title: "Medical exam follow-up",
      targetDate: "2027-01-12",
      documentsReceivedCsv: "ID Proof",
      pendingItemsCsv: "ECG report",
      restrictedSensitive: true,
      agentNotes: "Sensitive details hidden by default",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("servicing_cases").get());

  // Commission config & actual entry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("commission_configs").doc("cfg_endow").set({
      userId: ALICE_UID,
      planCategory: "Endowment",
      firstYearRatePct: 25,
      renewalRatePct: 5,
      sourceNote: "Agent-entered illustrative table",
      effectiveFromIso: "2026-04-01",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("commission_configs").doc("cfg_bad").set({
      userId: ALICE_UID,
      planCategory: "Bad",
      firstYearRatePct: 95,
      renewalRatePct: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("commission_entries").doc("com_1").set({
      userId: ALICE_UID,
      policyId: "",
      policyNumberSnapshot: "812345678",
      customerNameSnapshot: "Arjun Verma",
      amountCredited: 11250,
      creditedDate: "2026-12-20",
      entryType: "FIRST_YEAR",
      statementRef: "STMT-DEC-26",
      notes: "Credited per agency statement",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("commission_entries").get());

  // AI action log is append-only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_action_logs").doc("ai_1").set({
      userId: ALICE_UID,
      actionType: "DAILY_SUMMARY",
      promptSummary: "Generate daily business summary",
      responseSummary: "Highlighted 2 overdue tasks and 1 upcoming maturity.",
      modelUsed: "gemini-4-hydrogen",
      humanConfirmed: true,
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_action_logs").doc("ai_1").update({
      responseSummary: "Tampered",
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ai_action_logs").get());
});


