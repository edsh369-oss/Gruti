const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const EMP_UID = "employee_uid_1";
const BOSS_UID = "boss_uid_2";
const STRANGER_UID = "stranger_uid_3";
const WORKSPACE_ID = "ws_alpha_001";
const INVITE_CODE = "AB3K9M";
const JOB_ID = "job_001";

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

function nowPast(offsetMs = 1000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(EMP_UID).get());
  await assertFails(unauth.collection("workspaces").doc(WORKSPACE_ID).get());
  await assertFails(unauth.collection("invites").doc(INVITE_CODE).get());
  await assertFails(unauth.collection("workspaces").where("memberUids", "array-contains", EMP_UID).get());
  await assertFails(unauth.collection("workspaces").doc(WORKSPACE_ID).collection("jobs").get());
});

test("User profile PII is isolated to owner and listing is forbidden", async () => {
  const empDb = testEnv.authenticatedContext(EMP_UID).firestore();
  const bossDb = testEnv.authenticatedContext(BOSS_UID).firestore();
  const ts = nowPast(5000);

  await assertSucceeds(
    empDb.collection("users").doc(EMP_UID).set({
      userId: EMP_UID,
      displayName: "Carlos Méndez",
      email: "carlos@example.com",
      defaultRole: "EMPLOYEE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(empDb.collection("users").doc(EMP_UID).get());
  await assertFails(bossDb.collection("users").doc(EMP_UID).get());
  await assertFails(empDb.collection("users").get());
  await assertFails(
    empDb.collection("users").doc(EMP_UID).update({
      createdAt: nowPast(1000),
      updatedAt: nowPast(1000),
    })
  );
  // Reject @DocumentId "id" key injection
  await assertFails(
    empDb.collection("users").doc("another_user").set({
      id: "another_user",
      userId: "another_user",
      displayName: "Fake",
      defaultRole: "EMPLOYEE",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Reject future timestamp
  await assertFails(
    empDb.collection("users").doc(EMP_UID).update({
      displayName: "Carlos Updated",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Workspace creation, invite lookup, Boss join, and stranger denial", async () => {
  const empDb = testEnv.authenticatedContext(EMP_UID).firestore();
  const bossDb = testEnv.authenticatedContext(BOSS_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const ts = nowPast(10000);

  await assertSucceeds(
    empDb.collection("workspaces").doc(WORKSPACE_ID).set({
      ownerUid: EMP_UID,
      name: "Servicios Eléctricos",
      inviteCode: INVITE_CODE,
      memberUids: [EMP_UID],
      employeeUid: EMP_UID,
      employeeName: "Carlos Méndez",
      bossUid: "",
      bossName: "",
      defaultCommissionPct: 15,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    empDb.collection("invites").doc(INVITE_CODE).set({
      workspaceId: WORKSPACE_ID,
      workspaceName: "Servicios Eléctricos",
      creatorUid: EMP_UID,
      creatorRole: "EMPLOYEE",
      createdAt: ts,
    })
  );

  // Listing invites is forbidden; direct get by exact code succeeds
  await assertFails(bossDb.collection("invites").get());
  await assertSucceeds(bossDb.collection("invites").doc(INVITE_CODE).get());

  // Stranger cannot read or list workspace
  await assertFails(strangerDb.collection("workspaces").doc(WORKSPACE_ID).get());
  await assertFails(strangerDb.collection("workspaces").get());

  // Boss joins workspace
  await assertSucceeds(
    bossDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [EMP_UID, BOSS_UID],
      bossUid: BOSS_UID,
      bossName: "Laura Gómez",
      updatedAt: nowPast(2000),
    })
  );

  // Member query aligned with rules succeeds; unfiltered fails
  await assertSucceeds(
    bossDb.collection("workspaces").where("memberUids", "array-contains", BOSS_UID).get()
  );
  await assertFails(bossDb.collection("workspaces").get());

  // Stranger still cannot hijack boss role once filled
  await assertFails(
    strangerDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [EMP_UID, BOSS_UID, STRANGER_UID],
      bossUid: STRANGER_UID,
      bossName: "Attacker",
      updatedAt: nowPast(1000),
    })
  );
});

test("Job lifecycle: Employee creates/edits pending, Boss approves with commission, stranger blocked", async () => {
  const empDb = testEnv.authenticatedContext(EMP_UID).firestore();
  const bossDb = testEnv.authenticatedContext(BOSS_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const ts = nowPast(15000);

  // Seed workspace with both employee and boss
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("workspaces").doc(WORKSPACE_ID).set({
      ownerUid: EMP_UID,
      name: "Servicios Eléctricos",
      inviteCode: INVITE_CODE,
      memberUids: [EMP_UID, BOSS_UID],
      employeeUid: EMP_UID,
      employeeName: "Carlos Méndez",
      bossUid: BOSS_UID,
      bossName: "Laura Gómez",
      defaultCommissionPct: 15,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const jobRefEmp = empDb.collection("workspaces").doc(WORKSPACE_ID).collection("jobs").doc(JOB_ID);
  const jobRefBoss = bossDb.collection("workspaces").doc(WORKSPACE_ID).collection("jobs").doc(JOB_ID);
  const jobRefStranger = strangerDb.collection("workspaces").doc(WORKSPACE_ID).collection("jobs").doc(JOB_ID);

  // Employee cannot self-approve on create when boss is assigned
  await assertFails(
    jobRefEmp.set({
      workspaceId: WORKSPACE_ID,
      userId: EMP_UID,
      bossUid: BOSS_UID,
      memberUids: [EMP_UID, BOSS_UID],
      jobDateMillis: Date.now() - 86400000,
      description: "Intento de auto-aprobación",
      totalCharged: 1500,
      status: "REVIEWED",
      commissionType: "PERCENTAGE",
      commissionRate: 50,
      commissionFixedAmount: 0,
      commissionEarned: 750,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid Employee create (PENDING) with optional partCost and up to 2 photos
  await assertSucceeds(
    jobRefEmp.set({
      workspaceId: WORKSPACE_ID,
      userId: EMP_UID,
      bossUid: BOSS_UID,
      memberUids: [EMP_UID, BOSS_UID],
      jobDateMillis: Date.now() - 86400000,
      description: "Instalación de tablero eléctrico residencial",
      totalCharged: 2400,
      partCost: 400,
      photoBase64s: ["aGVsbG8=", "d29ybGQ="],
      status: "PENDING",
      commissionType: "NONE",
      commissionRate: 0,
      commissionFixedAmount: 0,
      commissionEarned: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject negative partCost
  await assertFails(
    jobRefEmp.update({
      partCost: -50,
      updatedAt: nowPast(5500),
    })
  );

  // Reject more than 2 photos
  await assertFails(
    jobRefEmp.update({
      photoBase64s: ["MQ==", "Mg==", "Mw=="],
      updatedAt: nowPast(5200),
    })
  );

  // Employee can edit description, amount, partCost & photos while pending
  await assertSucceeds(
    jobRefEmp.update({
      description: "Instalación de tablero eléctrico y pastillas",
      totalCharged: 2600,
      partCost: 500,
      photoBase64s: ["aGVsbG8="],
      updatedAt: nowPast(5000),
    })
  );

  // Employee cannot approve or assign commission when a separate Boss is assigned
  await assertFails(
    jobRefEmp.update({
      status: "REVIEWED",
      commissionType: "PERCENTAGE",
      commissionRate: 20,
      commissionFixedAmount: 0,
      commissionEarned: 520,
      reviewedByUid: EMP_UID,
      reviewedAt: nowPast(4000),
      updatedAt: nowPast(4000),
    })
  );

  // Stranger cannot read or update
  await assertFails(jobRefStranger.get());
  await assertFails(jobRefStranger.update({ description: "Hack" }));

  // Filtered queries match rules; unfiltered fails
  await assertSucceeds(
    bossDb.collection("workspaces").doc(WORKSPACE_ID).collection("jobs")
      .where("memberUids", "array-contains", BOSS_UID).get()
  );
  await assertFails(
    bossDb.collection("workspaces").doc(WORKSPACE_ID).collection("jobs").get()
  );

  // Boss approves with 15% commission
  await assertSucceeds(
    jobRefBoss.update({
      status: "REVIEWED",
      commissionType: "PERCENTAGE",
      commissionRate: 15,
      commissionFixedAmount: 0,
      commissionEarned: 390,
      bossNotes: "Trabajo entregado a tiempo",
      reviewedByUid: BOSS_UID,
      reviewedAt: nowPast(2000),
      updatedAt: nowPast(2000),
    })
  );

  // Employee cannot edit or delete after Boss approved (REVIEWED)
  await assertFails(
    jobRefEmp.update({
      totalCharged: 9999,
      updatedAt: nowPast(1000),
    })
  );
});

test("Solo owner mode allows creator to both register and review when no separate boss joined", async () => {
  const empDb = testEnv.authenticatedContext(EMP_UID).firestore();
  const ts = nowPast(10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("workspaces").doc("solo_ws").set({
      ownerUid: EMP_UID,
      name: "Mi Negocio",
      inviteCode: "SOLO99",
      memberUids: [EMP_UID],
      employeeUid: EMP_UID,
      employeeName: "Carlos Méndez",
      bossUid: "",
      bossName: "",
      defaultCommissionPct: 10,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const jobRef = empDb.collection("workspaces").doc("solo_ws").collection("jobs").doc("solo_job_1");
  await assertSucceeds(
    jobRef.set({
      workspaceId: "solo_ws",
      userId: EMP_UID,
      bossUid: "",
      memberUids: [EMP_UID],
      jobDateMillis: Date.now(),
      description: "Mantenimiento preventivo de aire",
      totalCharged: 1000,
      status: "PENDING",
      commissionType: "NONE",
      commissionRate: 0,
      commissionFixedAmount: 0,
      commissionEarned: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Solo owner approves with fixed commission
  await assertSucceeds(
    jobRef.update({
      status: "REVIEWED",
      commissionType: "FIXED",
      commissionRate: 0,
      commissionFixedAmount: 180,
      commissionEarned: 180,
      bossNotes: "Bono fijo acordado",
      reviewedByUid: EMP_UID,
      reviewedAt: nowPast(1000),
      updatedAt: nowPast(1000),
    })
  );
});
