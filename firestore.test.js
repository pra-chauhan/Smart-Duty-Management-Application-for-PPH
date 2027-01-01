const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "prachauhan12@gmail.com";
const EMP1_UID = "emp_uid_001";
const EMP2_UID = "emp_uid_002";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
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

function adminCtx() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function unverifiedAdminEmailCtx() {
  return testEnv.authenticatedContext("spoof_admin", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

async function seedAdminAndEmployees() {
  const ts = pastTime(20000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({
      email: ADMIN_EMAIL,
      displayName: "Supervisor Admin",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(ADMIN_UID).set({
      email: ADMIN_EMAIL,
      displayName: "Supervisor Admin",
      role: "ADMIN",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(EMP1_UID).set({
      email: "nandan@example.com",
      displayName: "Dadan Singh",
      role: "EMPLOYEE",
      employeeId: "EMP001",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(EMP2_UID).set({
      email: "sanjay@example.com",
      displayName: "Sanjay Thapa",
      role: "EMPLOYEE",
      employeeId: "EMP002",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("employees").doc("EMP001").set({
      serialNumber: 1,
      name: "Dadan Singh",
      designation: "Gunman",
      active: true,
      linkedUid: EMP1_UID,
      linkedEmail: "nandan@example.com",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("employees").doc("EMP002").set({
      serialNumber: 2,
      name: "Sanjay Thapa",
      designation: "Gunman",
      active: true,
      linkedUid: EMP2_UID,
      linkedEmail: "sanjay@example.com",
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("1. Unauthenticated users are denied all reads and writes", async () => {
  await seedAdminAndEmployees();
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(EMP1_UID).get());
  await assertFails(db.collection("employees").doc("EMP001").get());
  await assertFails(db.collection("duty_registers").doc("2027-01-01").get());
  await assertFails(db.collection("duty_allocations").get());
  await assertFails(db.collection("overtime_entries").get());
  await assertFails(
    db.collection("duty_allocations").doc("2027-01-01_EMP001").set({
      dateIso: "2027-01-01",
      employeeId: "EMP001",
      serialNumber: 1,
      employeeName: "Dadan Singh",
      designation: "Gunman",
      shiftCode: "SHIFT_1",
      startTime: "07:00 AM",
      endTime: "02:00 PM",
      location: "Gate No. 1",
      extendsNextDay: false,
      regularHours: 7,
      published: true,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("2. Unverified spoofed admin email is rejected", async () => {
  const spoofDb = unverifiedAdminEmailCtx().firestore();
  const ts = pastTime();
  await assertFails(
    spoofDb.collection("admins").doc("spoof_admin").set({
      email: ADMIN_EMAIL,
      displayName: "Spoof",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(spoofDb.collection("employees").get());
});

test("3. Admin can bootstrap self, manage employees, registers, drafts, published rosters, and OT", async () => {
  const db = adminCtx().firestore();
  const ts = pastTime();

  await assertSucceeds(
    db.collection("admins").doc(ADMIN_UID).set({
      email: ADMIN_EMAIL,
      displayName: "Admin",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.collection("users").doc(ADMIN_UID).set({
      email: ADMIN_EMAIL,
      displayName: "Admin",
      role: "ADMIN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.collection("employees").doc("EMP001").set({
      serialNumber: 1,
      name: "Dadan Singh",
      designation: "Gunman",
      active: true,
      linkedUid: EMP1_UID,
      linkedEmail: "nandan@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.collection("duty_registers").doc("2027-01-01").set({
      dateIso: "2027-01-01",
      status: "DRAFT",
      notes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.collection("duty_allocations").doc("2027-01-01_EMP001").set({
      dateIso: "2027-01-01",
      employeeId: "EMP001",
      employeeUid: EMP1_UID,
      serialNumber: 1,
      employeeName: "Dadan Singh",
      designation: "Gunman",
      shiftCode: "SHIFT_3",
      startTime: "10:00 PM",
      endTime: "07:00 AM",
      location: "Gate No. 1",
      extendsNextDay: true,
      regularHours: 9,
      published: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.collection("overtime_entries").doc("2027-01-01_EMP001_1").set({
      dateIso: "2027-01-01",
      employeeId: "EMP001",
      employeeUid: EMP1_UID,
      employeeName: "Dadan Singh",
      designation: "Gunman",
      startMinutes: 1320,
      endMinutes: 180,
      durationMinutes: 300,
      location: "Plant",
      extendsNextDay: true,
      notes: "Night extra coverage",
      published: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Admin update preserving createdAt
  await assertSucceeds(
    db.collection("duty_allocations").doc("2027-01-01_EMP001").update({
      published: true,
      location: "Office",
      updatedAt: pastTime(1000),
    })
  );
  // Reject future timestamp
  await assertFails(
    db.collection("duty_allocations").doc("2027-01-01_EMP001").update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("4. Employees see ONLY their own published allocations & OT, never drafts or other employees", async () => {
  await seedAdminAndEmployees();
  const ts = pastTime(15000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("duty_registers").doc("2027-01-01").set({
      dateIso: "2027-01-01",
      status: "PUBLISHED",
      notes: "",
      createdAt: ts,
      updatedAt: ts,
      publishedAt: ts,
    });
    await db.collection("duty_registers").doc("2027-01-02").set({
      dateIso: "2027-01-02",
      status: "DRAFT",
      notes: "",
      createdAt: ts,
      updatedAt: ts,
    });
    // EMP001 published
    await db.collection("duty_allocations").doc("2027-01-01_EMP001").set({
      dateIso: "2027-01-01",
      employeeId: "EMP001",
      employeeUid: EMP1_UID,
      serialNumber: 1,
      employeeName: "Dadan Singh",
      designation: "Gunman",
      shiftCode: "SHIFT_1",
      startTime: "07:00 AM",
      endTime: "02:00 PM",
      location: "Gate No. 1",
      extendsNextDay: false,
      regularHours: 7,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    });
    // EMP001 draft
    await db.collection("duty_allocations").doc("2027-01-02_EMP001").set({
      dateIso: "2027-01-02",
      employeeId: "EMP001",
      employeeUid: EMP1_UID,
      serialNumber: 1,
      employeeName: "Dadan Singh",
      designation: "Gunman",
      shiftCode: "REST",
      startTime: "REST",
      endTime: "REST",
      location: "REST",
      extendsNextDay: false,
      regularHours: 0,
      published: false,
      createdAt: ts,
      updatedAt: ts,
    });
    // EMP002 published
    await db.collection("duty_allocations").doc("2027-01-01_EMP002").set({
      dateIso: "2027-01-01",
      employeeId: "EMP002",
      employeeUid: EMP2_UID,
      serialNumber: 2,
      employeeName: "Sanjay Thapa",
      designation: "Gunman",
      shiftCode: "SHIFT_2",
      startTime: "02:00 PM",
      endTime: "10:00 PM",
      location: "Gate No. 2",
      extendsNextDay: false,
      regularHours: 8,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    });
    // OT entries
    await db.collection("overtime_entries").doc("2027-01-01_EMP001_1").set({
      dateIso: "2027-01-01",
      employeeId: "EMP001",
      employeeUid: EMP1_UID,
      employeeName: "Dadan Singh",
      designation: "Gunman",
      startMinutes: 900,
      endMinutes: 1080,
      durationMinutes: 180,
      location: "Jali",
      extendsNextDay: false,
      notes: "",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("overtime_entries").doc("2027-01-02_EMP001_2").set({
      dateIso: "2027-01-02",
      employeeId: "EMP001",
      employeeUid: EMP1_UID,
      employeeName: "Dadan Singh",
      designation: "Gunman",
      startMinutes: 600,
      endMinutes: 720,
      durationMinutes: 120,
      location: "Office",
      extendsNextDay: false,
      notes: "Draft OT",
      published: false,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const emp1Db = testEnv.authenticatedContext(EMP1_UID).firestore();

  // Allowed: own profile, own employee doc, own published allocation & OT queries
  await assertSucceeds(emp1Db.collection("users").doc(EMP1_UID).get());
  await assertSucceeds(emp1Db.collection("employees").doc("EMP001").get());
  await assertSucceeds(emp1Db.collection("duty_registers").doc("2027-01-01").get());
  await assertSucceeds(emp1Db.collection("duty_allocations").doc("2027-01-01_EMP001").get());
  await assertSucceeds(
    emp1Db
      .collection("duty_allocations")
      .where("employeeUid", "==", EMP1_UID)
      .where("published", "==", true)
      .get()
  );
  await assertSucceeds(
    emp1Db
      .collection("overtime_entries")
      .where("employeeUid", "==", EMP1_UID)
      .where("published", "==", true)
      .get()
  );

  // Denied: draft register, draft allocation, draft OT
  await assertFails(emp1Db.collection("duty_registers").doc("2027-01-02").get());
  await assertFails(emp1Db.collection("duty_allocations").doc("2027-01-02_EMP001").get());
  await assertFails(emp1Db.collection("overtime_entries").doc("2027-01-02_EMP001_2").get());

  // Denied: other employee's docs & unfiltered queries
  await assertFails(emp1Db.collection("users").doc(EMP2_UID).get());
  await assertFails(emp1Db.collection("employees").doc("EMP002").get());
  await assertFails(emp1Db.collection("employees").get());
  await assertFails(emp1Db.collection("duty_allocations").doc("2027-01-01_EMP002").get());
  await assertFails(emp1Db.collection("duty_allocations").where("employeeUid", "==", EMP1_UID).get());
  await assertFails(emp1Db.collection("duty_allocations").get());
  await assertFails(emp1Db.collection("overtime_entries").get());
});

test("5. Employees cannot edit duty, publish registers, or self-assign ADMIN role", async () => {
  await seedAdminAndEmployees();
  const emp1Db = testEnv.authenticatedContext(EMP1_UID).firestore();
  const ts = pastTime();

  await assertFails(
    emp1Db.collection("users").doc(EMP1_UID).update({ role: "ADMIN", updatedAt: ts })
  );
  await assertFails(
    emp1Db.collection("users").doc(EMP1_UID).update({ employeeId: "EMP002", updatedAt: ts })
  );
  await assertFails(
    emp1Db.collection("admins").doc(EMP1_UID).set({ createdAt: ts, updatedAt: ts })
  );
  await assertFails(
    emp1Db.collection("duty_registers").doc("2027-01-01").set({
      dateIso: "2027-01-01",
      status: "PUBLISHED",
      notes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    emp1Db.collection("duty_allocations").doc("2027-01-01_EMP001").set({
      dateIso: "2027-01-01",
      employeeId: "EMP001",
      employeeUid: EMP1_UID,
      serialNumber: 1,
      employeeName: "Dadan Singh",
      designation: "Gunman",
      shiftCode: "REST",
      startTime: "REST",
      endTime: "REST",
      location: "REST",
      extendsNextDay: false,
      regularHours: 0,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("6. Validation rejects invalid docId, invalid employeeCode, and extra @DocumentId field", async () => {
  const db = adminCtx().firestore();
  const ts = pastTime();
  // Bad allocation ID mismatch
  await assertFails(
    db.collection("duty_allocations").doc("wrong_id").set({
      dateIso: "2027-01-01",
      employeeId: "EMP001",
      serialNumber: 1,
      employeeName: "Dadan Singh",
      designation: "Gunman",
      shiftCode: "SHIFT_1",
      startTime: "07:00 AM",
      endTime: "02:00 PM",
      location: "Gate No. 1",
      extendsNextDay: false,
      regularHours: 7,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Extra `id` key forbidden
  await assertFails(
    db.collection("employees").doc("EMP001").set({
      id: "EMP001",
      serialNumber: 1,
      name: "Dadan Singh",
      designation: "Gunman",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Bad employee code
  await assertFails(
    db.collection("employees").doc("BAD_CODE").set({
      serialNumber: 1,
      name: "Dadan Singh",
      designation: "Gunman",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
