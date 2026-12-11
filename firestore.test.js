const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_college_uid";
const BOB_UID = "bob_college_uid";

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

test("Unauthenticated context: denied on all college collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("students").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("departments").doc("dept_cse").set({
      userId: ALICE_UID,
      name: "Computer Science",
      code: "CSE",
      headName: "Dr. Rao",
      coursesCount: 2,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's college tenant data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("departments").doc("dept_cse").set({
      userId: ALICE_UID,
      name: "Computer Science",
      code: "CSE",
      headName: "Dr. Rao",
      coursesCount: 2,
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("departments").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("departments").doc("dept_cse").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("departments").doc("dept_cse").update({
      name: "Hijacked Dept",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Settings & Student CRUD: Kotlin payloads succeed, shadow fields & invalid bounds fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("config").set({
      userId: ALICE_UID,
      collegeName: "Apex Institute",
      academicYear: "2025-2026",
      minAttendancePercent: 75,
      lockWindowHours: 24,
      adminUsername: "admin",
      adminPasswordHash: "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4:00112233445566778899aabbccddeeff",
      seeded: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid Student create (no @DocumentId `id` key)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("stu_cs2024001").set({
      userId: ALICE_UID,
      rollNumber: "CS2024001",
      fullName: "Aarav Patel",
      email: "aarav@apex.edu",
      mobile: "9876541001",
      gender: "Male",
      dateOfBirth: "2005-03-14",
      departmentCode: "CSE",
      course: "B.Tech CSE",
      year: 3,
      semester: 5,
      section: "A",
      academicYear: "2025-2026",
      admissionDate: "2024-08-01",
      parentName: "Ramesh Patel",
      parentContact: "9876501001",
      address: "Campus Hostel",
      passwordHash: "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4:00112233445566778899aabbccddeeff",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("stu_ghost").set({
      id: "stu_ghost",
      userId: ALICE_UID,
      rollNumber: "CS2024999",
      fullName: "Ghost Student",
      email: "ghost@apex.edu",
      mobile: "9876541099",
      gender: "Male",
      dateOfBirth: "2005-03-14",
      departmentCode: "CSE",
      course: "B.Tech CSE",
      year: 3,
      semester: 5,
      section: "A",
      academicYear: "2025-2026",
      admissionDate: "2024-08-01",
      parentName: "Ghost Parent",
      parentContact: "9876501099",
      address: "Campus",
      passwordHash: "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4:00112233445566778899aabbccddeeff",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("departments").doc("dept_bad").set({
      userId: ALICE_UID,
      name: "Future Dept",
      code: "FUT",
      headName: "Dr. Future",
      coursesCount: 1,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Partial update on student preserves createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("stu_cs2024001").update({
      mobile: "9999988888",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject createdAt tampering on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("stu_cs2024001").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Attendance session, records, leave/correction workflow, and immutable audit logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      departmentCode: "CSE",
      semester: 5,
      section: "A",
      subjectId: "sub_cs501",
      subjectCode: "CS501",
      subjectName: "Data Structures",
      staffCode: "STF-101",
      staffName: "Prof. Ananya Sharma",
      sessionDate: "2026-12-11",
      periodNumber: 1,
      sessionKey: "CS501_2026-12-11_P1_A",
      qrToken: "AB12CD",
      qrActive: true,
      locked: false,
      cancelled: false,
      presentCount: 1,
      absentCount: 0,
      leaveCount: 0,
      totalStudents: 1,
      lastModifiedBy: "Prof. Ananya Sharma",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("attendance").doc("rec_1").set({
      userId: ALICE_UID,
      sessionId: "sess_1",
      sessionKey: "CS501_2026-12-11_P1_A",
      studentRoll: "CS2024001",
      studentName: "Aarav Patel",
      subjectId: "sub_cs501",
      subjectCode: "CS501",
      subjectName: "Data Structures",
      departmentCode: "CSE",
      semester: 5,
      section: "A",
      sessionDate: "2026-12-11",
      periodNumber: 1,
      status: "PRESENT",
      markedVia: "QR",
      markedBy: "QR Self Check-In",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Leave request must start PENDING
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("leave_requests").doc("lv_bad").set({
      userId: ALICE_UID,
      studentRoll: "CS2024001",
      studentName: "Aarav Patel",
      departmentCode: "CSE",
      semester: 5,
      fromDate: "2026-12-15",
      toDate: "2026-12-16",
      reason: "Trying to self-approve",
      leaveType: "MEDICAL",
      status: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("leave_requests").doc("lv_1").set({
      userId: ALICE_UID,
      studentRoll: "CS2024001",
      studentName: "Aarav Patel",
      departmentCode: "CSE",
      semester: 5,
      fromDate: "2026-12-15",
      toDate: "2026-12-16",
      reason: "Medical checkup",
      leaveType: "MEDICAL",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Audit logs are append-only (immutable)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1").set({
      userId: ALICE_UID,
      actorRole: "ADMIN",
      actorId: "admin",
      actorName: "System Admin",
      action: "CREATE_SESSION",
      entityType: "SESSION",
      details: "Created CS501 session",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1").update({
      details: "Tampered log",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1").delete()
  );
});
