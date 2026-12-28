const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ROHMAN_UID = "rohman_uid_001";
const OTHER_UID = "other_uid_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTxPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    category: "ROHMAN",
    type: "IN",
    amount: 250000,
    note: "Setoran tabungan mingguan",
    transactionDateMillis: Date.now() - 3600000,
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

test("Pengguna belum login ditolak membaca, list, dan menulis", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const colRef = unauthDb.collection("users").doc(ROHMAN_UID).collection("transactions");
  await assertFails(colRef.get());
  await assertFails(colRef.doc("tx_1").get());
  await assertFails(colRef.doc("tx_1").set(validTxPayload(ROHMAN_UID)));
});

test("Pemilik dapat membuat transaksi untuk semua 4 kategori dan list koleksi kosong", async () => {
  const db = testEnv.authenticatedContext(ROHMAN_UID).firestore();
  const colRef = db.collection("users").doc(ROHMAN_UID).collection("transactions");

  // List on empty subcollection must succeed
  await assertSucceeds(colRef.get());

  const categories = ["MBAH_KASMINI", "ROHMAN", "DALAM_ATM", "LUAR_ATM"];
  for (let i = 0; i < categories.length; i++) {
    await assertSucceeds(
      colRef.doc(`tx_cat_${i}`).set(
        validTxPayload(ROHMAN_UID, {
          category: categories[i],
          type: i % 2 === 0 ? "IN" : "OUT",
          amount: 100000 * (i + 1),
          note: `Catatan ${categories[i]}`,
        })
      )
    );
  }

  // With optional transferGroupId
  await assertSucceeds(
    colRef.doc("tx_transfer_1").set(
      validTxPayload(ROHMAN_UID, {
        category: "DALAM_ATM",
        type: "OUT",
        transferGroupId: "grp_abc_123",
      })
    )
  );
  await assertSucceeds(
    colRef.doc("tx_transfer_2").set(
      validTxPayload(ROHMAN_UID, {
        category: "LUAR_ATM",
        type: "IN",
        transferGroupId: "grp_abc_123",
      })
    )
  );

  // List populated collection succeeds
  await assertSucceeds(colRef.get());
});

test("Update parsial berhasil namun field immutable dan field asing ditolak", async () => {
  const db = testEnv.authenticatedContext(ROHMAN_UID).firestore();
  const docRef = db
    .collection("users")
    .doc(ROHMAN_UID)
    .collection("transactions")
    .doc("tx_edit");

  await assertSucceeds(docRef.set(validTxPayload(ROHMAN_UID)));

  // Valid partial update
  await assertSucceeds(
    docRef.update({
      category: "LUAR_ATM",
      type: "OUT",
      amount: 75000,
      note: "Diambil tunai",
      transactionDateMillis: Date.now() - 5000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject mutating userId
  await assertFails(
    docRef.update({
      userId: OTHER_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject shadow/ghost field on update
  await assertFails(
    docRef.update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject invalid amount
  await assertFails(
    docRef.update({
      amount: 0,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Valid delete
  await assertSucceeds(docRef.delete());
});

test("Validasi ketat menolak kategori tidak dikenal, id di body, nominal negatif, catatan panjang, dan timestamp masa depan", async () => {
  const db = testEnv.authenticatedContext(ROHMAN_UID).firestore();
  const colRef = db.collection("users").doc(ROHMAN_UID).collection("transactions");

  // Unknown category
  await assertFails(
    colRef.doc("tx_bad_cat").set(validTxPayload(ROHMAN_UID, { category: "LAINNYA" }))
  );

  // Forbidden @DocumentId "id" key in body
  await assertFails(
    colRef.doc("tx_with_id").set(validTxPayload(ROHMAN_UID, { id: "tx_with_id" }))
  );

  // Negative amount
  await assertFails(
    colRef.doc("tx_neg").set(validTxPayload(ROHMAN_UID, { amount: -5000 }))
  );

  // Oversized note (> 200 chars)
  await assertFails(
    colRef.doc("tx_long_note").set(validTxPayload(ROHMAN_UID, { note: "a".repeat(201) }))
  );

  // Future timestamp
  await assertFails(
    colRef.doc("tx_future").set(
      validTxPayload(ROHMAN_UID, {
        createdAt: new Date(Date.now() + 120000),
        updatedAt: new Date(Date.now() + 120000),
      })
    )
  );

  // Shadow/ghost field on create
  await assertFails(
    colRef.doc("tx_ghost").set(validTxPayload(ROHMAN_UID, { role: "admin" }))
  );

  // Explicit null optional field rejected (Kotlin strips nulls)
  await assertFails(
    colRef.doc("tx_null_opt").set(validTxPayload(ROHMAN_UID, { transferGroupId: null }))
  );
});

test("Isolasi antar pengguna: pengguna lain tidak bisa membaca, menulis, mengubah, atau menghapus data Rohman", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ROHMAN_UID)
      .collection("transactions")
      .doc("tx_rohman")
      .set(validTxPayload(ROHMAN_UID));
  });

  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const rohmanCol = otherDb
    .collection("users")
    .doc(ROHMAN_UID)
    .collection("transactions");

  await assertFails(rohmanCol.get());
  await assertFails(rohmanCol.doc("tx_rohman").get());
  await assertFails(rohmanCol.doc("tx_inject").set(validTxPayload(ROHMAN_UID)));
  await assertFails(
    rohmanCol.doc("tx_rohman").update({
      note: "Diubah orang lain",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(rohmanCol.doc("tx_rohman").delete());
});
