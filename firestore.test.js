const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SELLER_UID = "seller_alice_123";
const BUYER_UID = "buyer_bob_456";
const OTHER_UID = "other_charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPropertyPayload(sellerId = SELLER_UID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    sellerId,
    sellerName: "Alice Johnson",
    title: "Sunlit Cedar Home",
    propertyType: "HOUSE",
    price: 450000,
    areaSqFt: 2400,
    bedrooms: 4,
    bathrooms: 3,
    city: "Austin",
    locality: "Zilker Park",
    description: "Modern two-story cedar home with open living room.",
    imageKey: "HOUSE",
    listingStatus: "ACTIVE",
    visibility: "PUBLIC",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validDealPayload(propertyId = "prop_1", overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    propertyId,
    propertyTitle: "Sunlit Cedar Home",
    propertyCity: "Austin",
    propertyImageKey: "HOUSE",
    askingPrice: 450000,
    offerPrice: 435000,
    buyerId: BUYER_UID,
    buyerName: "Bob Smith",
    sellerId: SELLER_UID,
    sellerName: "Alice Johnson",
    participantUids: [BUYER_UID, SELLER_UID],
    note: "Pre-approved financing, 30-day closing.",
    dealStatus: "PENDING",
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

// --- PROPERTY LISTINGS SECURITY TESTS ---

test("Unauthenticated user cannot read or write properties or deals", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("properties").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("properties").doc("prop_1").set(validPropertyPayload()));
  await assertFails(unauthDb.collection("deals").where("buyerId", "==", BUYER_UID).get());
});

test("Seller can create, update, query, and delete own ACTIVE property; ghost fields and @DocumentId rejected", async () => {
  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();

  // Valid create (no 'id' field)
  await assertSucceeds(
    sellerDb.collection("properties").doc("prop_1").set(validPropertyPayload())
  );

  // Reject 'id' field inside payload (Kotlin @DocumentId parity)
  await assertFails(
    sellerDb.collection("properties").doc("prop_id_leak").set(validPropertyPayload(SELLER_UID, { id: "prop_id_leak" }))
  );

  // Reject ghost field
  await assertFails(
    sellerDb.collection("properties").doc("prop_ghost").set(validPropertyPayload(SELLER_UID, { isVerified: true }))
  );

  // Reject future timestamp
  await assertFails(
    sellerDb.collection("properties").doc("prop_future").set(
      validPropertyPayload(SELLER_UID, { createdAt: new Date(Date.now() + 60000), updatedAt: new Date(Date.now() + 60000) })
    )
  );

  // Valid partial update by seller
  await assertSucceeds(
    sellerDb.collection("properties").doc("prop_1").update({
      price: 440000,
      title: "Updated Cedar Home",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt update
  await assertFails(
    sellerDb.collection("properties").doc("prop_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Filtered Kotlin queries succeed; unfiltered list fails
  await assertSucceeds(sellerDb.collection("properties").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(sellerDb.collection("properties").where("sellerId", "==", SELLER_UID).get());
  await assertFails(sellerDb.collection("properties").get());

  // Delete ACTIVE property succeeds
  await assertSucceeds(sellerDb.collection("properties").doc("prop_1").delete());
});

test("Other user cannot edit or delete seller's property, nor view PRIVATE property", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("properties").doc("prop_pub").set(validPropertyPayload(SELLER_UID));
    await ctx.firestore().collection("properties").doc("prop_priv").set(validPropertyPayload(SELLER_UID, { visibility: "PRIVATE" }));
  });

  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  await assertSucceeds(buyerDb.collection("properties").doc("prop_pub").get());
  await assertFails(buyerDb.collection("properties").doc("prop_priv").get());
  await assertFails(buyerDb.collection("properties").doc("prop_pub").update({ price: 1, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(buyerDb.collection("properties").doc("prop_pub").delete());
});

test("SOLD property is terminally locked against edits and deletion", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("properties").doc("prop_sold").set(validPropertyPayload(SELLER_UID, { listingStatus: "SOLD" }));
  });

  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  await assertFails(sellerDb.collection("properties").doc("prop_sold").update({ price: 500000, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(sellerDb.collection("properties").doc("prop_sold").delete());
});

// --- DEALS SECURITY TESTS ---

test("Buyer can submit a deal on an active property, seller can accept & complete, third party denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("properties").doc("prop_1").set(validPropertyPayload(SELLER_UID));
  });

  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  // Seller cannot make an offer on their own property
  await assertFails(
    sellerDb.collection("deals").doc("deal_self").set(validDealPayload("prop_1", { buyerId: SELLER_UID, participantUids: [SELLER_UID, SELLER_UID] }))
  );

  // Buyer creates valid PENDING deal
  await assertSucceeds(
    buyerDb.collection("deals").doc("deal_1").set(validDealPayload("prop_1"))
  );

  // Unrelated third party cannot read or list or update the deal
  await assertFails(otherDb.collection("deals").doc("deal_1").get());
  await assertFails(otherDb.collection("deals").get());
  await assertFails(otherDb.collection("deals").doc("deal_1").update({ dealStatus: "ACCEPTED", updatedAt: new Date(Date.now() - 500) }));

  // Participant queries succeed
  await assertSucceeds(buyerDb.collection("deals").where("buyerId", "==", BUYER_UID).get());
  await assertSucceeds(sellerDb.collection("deals").where("sellerId", "==", SELLER_UID).get());

  // Buyer cannot self-accept a deal
  await assertFails(
    buyerDb.collection("deals").doc("deal_1").update({ dealStatus: "ACCEPTED", updatedAt: new Date(Date.now() - 500) })
  );

  // Buyer can revise pending offer price/note
  await assertSucceeds(
    buyerDb.collection("deals").doc("deal_1").update({
      offerPrice: 442000,
      note: "Increased offer!",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Seller accepts deal and marks property IN_DEAL
  await assertSucceeds(
    sellerDb.collection("deals").doc("deal_1").update({ dealStatus: "ACCEPTED", updatedAt: new Date(Date.now() - 300) })
  );
  await assertSucceeds(
    sellerDb.collection("properties").doc("prop_1").update({ listingStatus: "IN_DEAL", updatedAt: new Date(Date.now() - 300) })
  );

  // Buyer cannot withdraw after ACCEPTED
  await assertFails(
    buyerDb.collection("deals").doc("deal_1").update({ dealStatus: "WITHDRAWN", updatedAt: new Date(Date.now() - 200) })
  );

  // Seller completes deal and marks property SOLD
  await assertSucceeds(
    sellerDb.collection("deals").doc("deal_1").update({ dealStatus: "COMPLETED", updatedAt: new Date(Date.now() - 100) })
  );
  await assertSucceeds(
    sellerDb.collection("properties").doc("prop_1").update({ listingStatus: "SOLD", updatedAt: new Date(Date.now() - 100) })
  );

  // Terminal deal cannot be mutated further
  await assertFails(
    sellerDb.collection("deals").doc("deal_1").update({ dealStatus: "DECLINED", updatedAt: new Date(Date.now() - 50) })
  );
});

test("Saved properties subcollection is strictly owner-isolated", async () => {
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await assertSucceeds(
    buyerDb.collection("users").doc(BUYER_UID).collection("saved").doc("prop_1").set({
      propertyId: "prop_1",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(buyerDb.collection("users").doc(BUYER_UID).collection("saved").get());
  await assertFails(otherDb.collection("users").doc(BUYER_UID).collection("saved").get());
  await assertFails(otherDb.collection("users").doc(BUYER_UID).collection("saved").doc("prop_2").set({
    propertyId: "prop_2",
    createdAt: new Date(Date.now() - 1000),
  }));
});
