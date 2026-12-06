const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_owner_1";
const ADMIN_EMAIL = "ankhiyakanaram@gmail.com";
const ALICE_UID = "villager_alice_123";
const BOB_UID = "villager_bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function validWorkerPayload(ownerId = ADMIN_UID) {
  const ts = pastDate(10000);
  return {
    ownerId,
    name: "Ramesh Kumar",
    trade: "ELECTRICIAN",
    area: "Ward 4 - Main Bazaar",
    experienceYears: 8,
    visitCharge: 150,
    availability: "AVAILABLE",
    bio: "House wiring, MCB, and motor starter specialist.",
    skills: ["Wiring", "MCB Repair", "Inverter"],
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validOfferPayload(ownerId = ADMIN_UID) {
  const ts = pastDate(10000);
  return {
    ownerId,
    title: "New Customer Welcome Offer",
    code: "APNO50",
    description: "Flat Rs 50 off on your first electric or plumbing booking.",
    discountType: "FLAT",
    discountValue: 50,
    minOrderAmount: 100,
    newCustomerOnly: true,
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validBookingPayload(userId = ALICE_UID, workerId = "worker_1") {
  const ts = pastDate(10000);
  return {
    userId,
    customerName: "Sita Devi",
    customerPhone: "9876543210",
    villageAddress: "Ward 2, Near Panchayat Bhawan",
    workerId,
    workerName: "Ramesh Kumar",
    workerTrade: "ELECTRICIAN",
    serviceTask: "MCB & Switchboard Repair",
    preferredSlot: "MORNING",
    scheduledDate: "Today",
    notes: "Kitchen switch sparking",
    appliedOfferCode: "APNO50",
    discountAmount: 50,
    estimatedCharge: 100,
    status: "PENDING",
    reviewed: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validReviewPayload(userId = ALICE_UID, workerId = "worker_1", bookingId = "booking_1") {
  const ts = pastDate(10000);
  return {
    userId,
    workerId,
    bookingId,
    reviewerName: "Sita Devi",
    rating: 5,
    comment: "Arrived on time and fixed wiring cleanly.",
    visible: true,
    adminReply: "",
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users are denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("workers").where("active", "==", true).get());
  await assertFails(unauthDb.collection("offers").where("active", "==", true).get());
  await assertFails(unauthDb.collection("bookings").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("reviews").where("visible", "==", true).get());
  await assertFails(
    unauthDb.collection("workers").doc("w1").set(validWorkerPayload())
  );
});

test("Spoofed admin with unverified email is rejected", async () => {
  const spoofDb = spoofedAdminContext().firestore();
  await assertFails(
    spoofDb.collection("workers").doc("w1").set(validWorkerPayload("spoof_uid"))
  );
});

test("Admin can create, update availability, and manage workers and offers; customers cannot", async () => {
  const admDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    admDb.collection("workers").doc("worker_1").set(validWorkerPayload())
  );
  await assertSucceeds(
    admDb.collection("workers").doc("worker_1").update({
      availability: "BUSY",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    admDb.collection("offers").doc("offer_1").set(validOfferPayload())
  );

  // Customer cannot create or modify worker or offer
  await assertFails(
    aliceDb.collection("workers").doc("worker_2").set(validWorkerPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("workers").doc("worker_1").update({
      availability: "OFF_DUTY",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("offers").doc("offer_1").update({
      discountValue: 999,
      updatedAt: pastDate(500),
    })
  );

  // Customer filtered queries succeed; unfiltered queries fail
  await assertSucceeds(
    aliceDb.collection("workers").where("active", "==", true).get()
  );
  await assertFails(aliceDb.collection("workers").get());
  await assertSucceeds(
    aliceDb.collection("offers").where("active", "==", true).get()
  );
  await assertFails(aliceDb.collection("offers").get());
});

test("Customer can create booking for existing worker, cancel PENDING, and read only own bookings", async () => {
  const admDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    admDb.collection("workers").doc("worker_1").set(validWorkerPayload())
  );

  // Reject booking referencing non-existent worker
  await assertFails(
    aliceDb.collection("bookings").doc("b_orphan").set(validBookingPayload(ALICE_UID, "missing_worker"))
  );

  // Reject booking with @DocumentId `id` field injected
  await assertFails(
    aliceDb.collection("bookings").doc("b_with_id").set({
      id: "b_with_id",
      ...validBookingPayload(ALICE_UID, "worker_1"),
    })
  );

  // Valid booking create
  await assertSucceeds(
    aliceDb.collection("bookings").doc("booking_1").set(validBookingPayload(ALICE_UID, "worker_1"))
  );

  // Cross-user isolation (PII protection)
  await assertFails(bobDb.collection("bookings").doc("booking_1").get());
  await assertFails(bobDb.collection("bookings").where("userId", "==", ALICE_UID).get());
  await assertFails(
    bobDb.collection("bookings").doc("booking_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(500),
    })
  );

  // Alice filtered query succeeds; unfiltered query fails
  await assertSucceeds(
    aliceDb.collection("bookings").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("bookings").get());

  // Admin can confirm and complete booking, and list all bookings
  await assertSucceeds(admDb.collection("bookings").get());
  await assertSucceeds(
    admDb.collection("bookings").doc("booking_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(500),
    })
  );

  // Customer cannot cancel once COMPLETED
  await assertFails(
    aliceDb.collection("bookings").doc("booking_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(200),
    })
  );

  // Customer can mark reviewed once COMPLETED
  await assertSucceeds(
    aliceDb.collection("bookings").doc("booking_1").update({
      reviewed: true,
      updatedAt: pastDate(100),
    })
  );
});

test("Reviews creation, customer query alignment, and admin moderation", async () => {
  const admDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    admDb.collection("workers").doc("worker_1").set(validWorkerPayload())
  );

  // Customer creates visible review
  await assertSucceeds(
    aliceDb.collection("reviews").doc("rev_1").set(validReviewPayload(ALICE_UID, "worker_1", "booking_1"))
  );

  // Customer cannot spoof adminReply on create
  await assertFails(
    aliceDb.collection("reviews").doc("rev_spoof").set({
      ...validReviewPayload(ALICE_UID, "worker_1", "booking_1"),
      adminReply: "Fake reply",
    })
  );

  // Customer cannot hide/show reviews or add adminReply
  await assertFails(
    aliceDb.collection("reviews").doc("rev_1").update({
      visible: false,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("reviews").doc("rev_1").update({
      rating: 1,
      comment: "Tampered",
      updatedAt: pastDate(500),
    })
  );

  // Admin can reply and toggle visibility
  await assertSucceeds(
    admDb.collection("reviews").doc("rev_1").update({
      adminReply: "Thank you for trusting ApnoFix!",
      visible: false,
      updatedAt: pastDate(500),
    })
  );

  // Bob's visible query succeeds (excludes hidden reviews) while unfiltered fails
  await assertSucceeds(
    bobDb.collection("reviews").where("visible", "==", true).get()
  );
  await assertFails(bobDb.collection("reviews").get());
  await assertSucceeds(admDb.collection("reviews").get());
});
