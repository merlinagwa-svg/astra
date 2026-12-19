const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_001";
const BOB = "bob_uid_002";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

const past = () => new Date(Date.now() - 2000);
const future = () => new Date(Date.now() + 60000);

test("Unauthenticated users cannot read or write any ASTRA data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE}/conversations`).get());
  await assertFails(unauth.collection(`users/${ALICE}/memories`).get());
  await assertFails(
    unauth.collection(`users/${ALICE}/tasks`).doc("t1").set({
      userId: ALICE,
      title: "Hacked",
      completed: false,
      priority: "HIGH",
      createdAt: past(),
      updatedAt: past(),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  const created = past();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE}/notes/note_1`).set({
      userId: ALICE,
      title: "Secret Note",
      body: "Private project notes",
      category: "Project",
      pinned: true,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bob = testEnv.authenticatedContext(BOB).firestore();
  await assertFails(bob.doc(`users/${ALICE}/notes/note_1`).get());
  await assertFails(bob.collection(`users/${ALICE}/notes`).get());
  await assertFails(
    bob.doc(`users/${ALICE}/notes/note_1`).update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(bob.doc(`users/${ALICE}/notes/note_1`).delete());
});

test("Conversation and message lifecycle enforces ownership, schema, and partial updates", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const created = past();

  await assertSucceeds(
    alice.doc(`users/${ALICE}/conversations/conv_1`).set({
      userId: ALICE,
      title: "Architecture Discussion",
      persona: "Principal Architect",
      modelId: "gemini-4-hydrogen",
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Ghost field rejected
  await assertFails(
    alice.doc(`users/${ALICE}/conversations/conv_bad`).set({
      userId: ALICE,
      title: "Bad",
      persona: "Default",
      archived: false,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Extra @DocumentId 'id' rejected
  await assertFails(
    alice.doc(`users/${ALICE}/conversations/conv_id`).set({
      id: "conv_id",
      userId: ALICE,
      title: "Has ID",
      persona: "Default",
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.doc(`users/${ALICE}/conversations/conv_future`).set({
      userId: ALICE,
      title: "Future",
      persona: "Default",
      archived: false,
      createdAt: future(),
      updatedAt: future(),
    })
  );

  // Valid message write and bookmark update
  await assertSucceeds(
    alice.doc(`users/${ALICE}/conversations/conv_1/messages/msg_1`).set({
      userId: ALICE,
      role: "user",
      content: "Design a multi-model router",
      modelId: "gemini-4-hydrogen",
      providerId: "GEMINI",
      bookmarked: false,
      latencyMs: 0,
      tokenCount: 6,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.doc(`users/${ALICE}/conversations/conv_1/messages/msg_1`).update({
      bookmarked: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject changing createdAt
  await assertFails(
    alice.doc(`users/${ALICE}/conversations/conv_1`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List queries succeed on empty/populated user subcollections
  await assertSucceeds(alice.collection(`users/${ALICE}/conversations`).get());
  await assertSucceeds(alice.collection(`users/${ALICE}/conversations/conv_1/messages`).get());
});

test("Memory, Task, Note, Research, and AuditLog validation rules work accurately", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const created = past();

  await assertSucceeds(
    alice.doc(`users/${ALICE}/memories/mem_1`).set({
      userId: ALICE,
      layer: "LONG_TERM",
      title: "Preferred language",
      content: "Prefers Kotlin and Jetpack Compose.",
      source: "User explicit approval",
      approved: true,
      tags: "kotlin,android",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    alice.doc(`users/${ALICE}/memories/mem_bad`).set({
      userId: ALICE,
      layer: "UNKNOWN_LAYER",
      title: "Bad",
      content: "Bad",
      source: "Test",
      approved: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.doc(`users/${ALICE}/tasks/task_1`).set({
      userId: ALICE,
      title: "Configure OpenAI key",
      completed: false,
      priority: "MEDIUM",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.doc(`users/${ALICE}/researchReports/rep_1`).set({
      userId: ALICE,
      query: "Latest Android Compose APIs",
      mode: "QUICK",
      summary: "Summary report",
      providerUsed: "Direct URL + Gemini",
      sourceCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Audit logs are append-only
  await assertSucceeds(
    alice.doc(`users/${ALICE}/auditLogs/log_1`).set({
      userId: ALICE,
      action: "KEY_SAVED",
      category: "SECURITY",
      detail: "Configured OpenAI API key in Android Keystore vault.",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    alice.doc(`users/${ALICE}/auditLogs/log_1`).update({
      action: "TAMPERED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("AgentRun enforces terminal state lock after COMPLETED", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const created = past();

  await assertSucceeds(
    alice.doc(`users/${ALICE}/agentRuns/run_1`).set({
      userId: ALICE,
      agentId: "developer",
      agentName: "Developer Agent",
      prompt: "Review auth architecture",
      status: "RUNNING",
      output: "Analyzing...",
      stepsUsed: 1,
      latencyMs: 1200,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.doc(`users/${ALICE}/agentRuns/run_1`).update({
      status: "COMPLETED",
      output: "Done reviewing.",
      stepsUsed: 2,
      latencyMs: 2400,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    alice.doc(`users/${ALICE}/agentRuns/run_1`).update({
      output: "Tampered after completion",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});
