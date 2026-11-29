const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_clinician_1";
const BOB_UID = "bob_clinician_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowTs() {
  return new Date();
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

async function seedPatient(docId, ownerId = ALICE_UID, authorizedUids = [ALICE_UID]) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const ts = nowTs();
    await ctx.firestore().collection("patients").doc(docId).set({
      ownerId,
      authorizedUids,
      patientCode: "PT-001",
      name: "Patient One",
      age: 62,
      ward: "ICU-A",
      assignedDoctorId: "doc_1",
      assignedDoctorName: "Dr. Rao",
      activeAlertId: "",
      alertEpisodeCounter: 0,
      latestRiskProbability: 0.0,
      latestRiskCategory: "NONE",
      latestVitalsSummary: "No readings yet",
      isSimulated: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated user: denied read/list across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("patients").get());
  await assertFails(unauth.collection("alerts").get());
  await assertFails(unauth.collection("vital_observations").get());
  await assertFails(unauth.collection("predictions").get());
  await assertFails(unauth.collection("doctors").get());
  await assertFails(unauth.collection("audit_logs").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
});

test("User profile: owner can create and update, cross-user read denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@hospital.org", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@hospital.org", email_verified: true }).firestore();
  const ts = nowTs();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Nurse Alice",
      email: "alice@hospital.org",
      workspaceRole: "NURSE",
      department: "ICU",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      workspaceRole: "ADMIN",
      ghostField: true,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      workspaceRole: "DOCTOR",
      updatedAt: ts,
    })
  );
});

test("Patients: authorized query alignment and cross-user isolation", async () => {
  await seedPatient("patient_1", ALICE_UID, [ALICE_UID]);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Unfiltered query must fail (rules are not filters)
  await assertFails(aliceDb.collection("patients").get());

  // Aligned array-contains query succeeds for Alice
  await assertSucceeds(
    aliceDb.collection("patients").where("authorizedUids", "array-contains", ALICE_UID).get()
  );

  // Bob cannot get or query Alice's private patient
  await assertFails(bobDb.collection("patients").doc("patient_1").get());
  await assertFails(
    bobDb.collection("patients").where("authorizedUids", "array-contains", ALICE_UID).get()
  );
});

test("Vital observations: enforces physiological bounds and append-only immutability", async () => {
  await seedPatient("patient_1");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowTs();

  // Invalid: diastolic >= systolic
  await assertFails(
    aliceDb.collection("vital_observations").doc("obs_bad_bp").set({
      ownerId: ALICE_UID,
      authorizedUids: [ALICE_UID],
      patientId: "patient_1",
      heartRate: 112,
      systolicBp: 90,
      diastolicBp: 95,
      spo2: 91,
      respiratoryRate: 24,
      temperatureC: 38.4,
      patientAge: 62,
      recordedByName: "Nurse Alice",
      isSimulated: true,
      createdAt: ts,
    })
  );

  // Valid observation
  await assertSucceeds(
    aliceDb.collection("vital_observations").doc("obs_1").set({
      ownerId: ALICE_UID,
      authorizedUids: [ALICE_UID],
      patientId: "patient_1",
      heartRate: 118,
      systolicBp: 94,
      diastolicBp: 60,
      spo2: 89,
      respiratoryRate: 26,
      temperatureC: 38.6,
      patientAge: 62,
      recordedByName: "Nurse Alice",
      isSimulated: true,
      createdAt: ts,
    })
  );

  // Append-only: update and delete must fail
  await assertFails(aliceDb.collection("vital_observations").doc("obs_1").update({ heartRate: 70 }));
  await assertFails(aliceDb.collection("vital_observations").doc("obs_1").delete());
});

test("Alerts: deduplication, no ACKNOWLEDGED->NEW regression, and RESOLVED terminal lock", async () => {
  await seedPatient("patient_1");
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowTs();
  const alertRef = aliceDb.collection("alerts").doc("patient_1_ep_1");

  // Cannot create directly as ACKNOWLEDGED
  await assertFails(
    aliceDb.collection("alerts").doc("bad_alert").set({
      ownerId: ALICE_UID,
      authorizedUids: [ALICE_UID],
      patientId: "patient_1",
      patientName: "Patient One",
      assignedDoctorId: "doc_1",
      assignedDoctorName: "Dr. Rao",
      latestPredictionId: "pred_1",
      episodeNumber: 1,
      riskProbability: 0.825,
      riskCategory: "HIGH RISK",
      prototypeThreshold: 0.5,
      abnormalFlags: 5,
      contributingSignals: ["Heart rate elevated (118 BPM)"],
      status: "ACKNOWLEDGED",
      occurrenceCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create NEW alert
  await assertSucceeds(
    alertRef.set({
      ownerId: ALICE_UID,
      authorizedUids: [ALICE_UID],
      patientId: "patient_1",
      patientName: "Patient One",
      assignedDoctorId: "doc_1",
      assignedDoctorName: "Dr. Rao",
      latestPredictionId: "pred_1",
      episodeNumber: 1,
      riskProbability: 0.825,
      riskCategory: "HIGH RISK",
      prototypeThreshold: 0.5,
      abnormalFlags: 5,
      contributingSignals: ["Heart rate elevated (118 BPM)", "SpO2 low (89%)"],
      status: "NEW",
      occurrenceCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Deduplicated update while NEW preserves status and increments occurrenceCount
  await assertSucceeds(
    alertRef.update({
      latestPredictionId: "pred_2",
      riskProbability: 0.84,
      occurrenceCount: 2,
      updatedAt: ts,
    })
  );

  // Acknowledge: NEW -> ACKNOWLEDGED
  await assertSucceeds(
    alertRef.update({
      status: "ACKNOWLEDGED",
      acknowledgedBy: "Dr. Rao",
      updatedAt: ts,
    })
  );

  // Deduplicated update must NOT regress ACKNOWLEDGED -> NEW
  await assertFails(
    alertRef.update({
      status: "NEW",
      occurrenceCount: 3,
      updatedAt: ts,
    })
  );

  // Deduplicated update while ACKNOWLEDGED keeps ACKNOWLEDGED
  await assertSucceeds(
    alertRef.update({
      latestPredictionId: "pred_3",
      occurrenceCount: 3,
      updatedAt: ts,
    })
  );

  // Resolve: ACKNOWLEDGED -> RESOLVED
  await assertSucceeds(
    alertRef.update({
      status: "RESOLVED",
      resolutionNote: "Oxygen therapy initiated, vitals stabilized.",
      updatedAt: ts,
    })
  );

  // Terminal state lock: RESOLVED alert cannot be modified
  await assertFails(
    alertRef.update({
      status: "NEW",
      occurrenceCount: 4,
      updatedAt: ts,
    })
  );
});

test("Vitals collection: enforces user isolation, physiological bounds, and immutability", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowTs();

  await assertFails(unauth.collection("vitals").get());
  await assertFails(aliceDb.collection("vitals").get());

  // Valid user-scoped vital sign entry
  await assertSucceeds(
    aliceDb.collection("vitals").doc("vital_1").set({
      userId: ALICE_UID,
      authorizedUids: [ALICE_UID],
      patientId: "",
      patientName: "Alice Patient",
      heartRate: 78,
      systolicBp: 120,
      diastolicBp: 80,
      bloodPressure: "120/80",
      spo2: 98,
      respiratoryRate: 16,
      temperatureC: 36.8,
      riskProbability: 0.14,
      riskCategory: "LOW RISK",
      statusIndicator: "NORMAL",
      abnormalSignals: [],
      recordedByName: "Alice Patient",
      createdAt: ts,
    })
  );

  // Query aligned to userId succeeds for Alice, denied for Bob
  await assertSucceeds(
    aliceDb.collection("vitals").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("vitals").doc("vital_1").get());
  await assertFails(bobDb.collection("vitals").where("userId", "==", ALICE_UID).get());

  // Append-only: updates/deletes blocked
  await assertFails(aliceDb.collection("vitals").doc("vital_1").update({ heartRate: 90 }));
  await assertFails(aliceDb.collection("vitals").doc("vital_1").delete());
});

test("Patient thresholds: validates bounds, preserves ownership, and enforces query alignment", async () => {
  await seedPatient("patient_1", ALICE_UID, [ALICE_UID]);
  const unauth = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowTs();

  await assertFails(unauth.collection("patient_thresholds").get());
  await assertFails(unauth.collection("patient_thresholds").doc("patient_1").get());
  await assertFails(aliceDb.collection("patient_thresholds").get());
  // Checking whether a threshold document exists before creation succeeds for signed-in users
  await assertSucceeds(aliceDb.collection("patient_thresholds").doc("patient_1").get());

  // Invalid bounds: minHeartRate >= maxHeartRate must fail
  await assertFails(
    aliceDb.collection("patient_thresholds").doc("patient_1").set({
      ownerId: ALICE_UID,
      authorizedUids: [ALICE_UID],
      patientId: "patient_1",
      patientName: "Patient One",
      minHeartRate: 140,
      maxHeartRate: 110,
      minSystolicBp: 95,
      maxSystolicBp: 160,
      minDiastolicBp: 50,
      maxDiastolicBp: 100,
      minSpo2: 94,
      minRespiratoryRate: 10,
      maxRespiratoryRate: 22,
      minTemperatureC: 35.5,
      maxTemperatureC: 38.0,
      alertsEnabled: true,
      updatedByName: "Dr. Alice",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Document ID must match patientId
  await assertFails(
    aliceDb.collection("patient_thresholds").doc("wrong_doc_id").set({
      ownerId: ALICE_UID,
      authorizedUids: [ALICE_UID],
      patientId: "patient_1",
      patientName: "Patient One",
      minHeartRate: 50,
      maxHeartRate: 100,
      minSystolicBp: 95,
      maxSystolicBp: 160,
      minDiastolicBp: 50,
      maxDiastolicBp: 100,
      minSpo2: 94,
      minRespiratoryRate: 10,
      maxRespiratoryRate: 22,
      minTemperatureC: 35.5,
      maxTemperatureC: 38.0,
      alertsEnabled: true,
      updatedByName: "Dr. Alice",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid threshold create
  await assertSucceeds(
    aliceDb.collection("patient_thresholds").doc("patient_1").set({
      ownerId: ALICE_UID,
      authorizedUids: [ALICE_UID],
      patientId: "patient_1",
      patientName: "Patient One",
      minHeartRate: 55,
      maxHeartRate: 115,
      minSystolicBp: 90,
      maxSystolicBp: 155,
      minDiastolicBp: 50,
      maxDiastolicBp: 95,
      minSpo2: 90,
      minRespiratoryRate: 10,
      maxRespiratoryRate: 24,
      minTemperatureC: 35.5,
      maxTemperatureC: 38.2,
      alertsEnabled: true,
      updatedByName: "Dr. Alice",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Aligned query succeeds for Alice and fails for Bob
  await assertSucceeds(
    aliceDb.collection("patient_thresholds").where("authorizedUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("patient_thresholds").doc("patient_1").get());
  await assertFails(
    bobDb.collection("patient_thresholds").where("authorizedUids", "array-contains", ALICE_UID).get()
  );

  // Valid partial update preserving ownerId, patientId, and createdAt
  await assertSucceeds(
    aliceDb.collection("patient_thresholds").doc("patient_1").update({
      minSpo2: 88,
      alertsEnabled: false,
      updatedByName: "Nurse Alice",
      updatedAt: nowTs(),
    })
  );

  // Cannot mutate patientId or ownerId on update
  await assertFails(
    aliceDb.collection("patient_thresholds").doc("patient_1").update({
      patientId: "patient_2",
      updatedAt: nowTs(),
    })
  );
  await assertFails(
    aliceDb.collection("patient_thresholds").doc("patient_1").update({
      ownerId: BOB_UID,
      updatedAt: nowTs(),
    })
  );
});

