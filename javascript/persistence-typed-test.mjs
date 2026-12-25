import { createRuntime, fakeProvider } from "@aither-runtime/sdk-js";

// Typed persistence status and retry results against a real persistent
// store. Needs a disposable PostgreSQL with pgvector and AITHER_PG_* in
// the environment. Opt-in with AITHERTEST_POSTGRES=1 so it never writes
// to a database by accident.
if (process.env.AITHERTEST_POSTGRES !== "1") {
  console.log("SKIP persistence-typed-test: set AITHERTEST_POSTGRES=1 with a disposable PostgreSQL and AITHER_PG_* set");
  process.exit(0);
}
// Persistence status and retry only report stores wrapped in the
// outbox write policy; a direct store has no pending state.
const pgFor = (name) => ({
  provider: "postgres",
  host: process.env.AITHER_PG_HOST ?? "127.0.0.1",
  port: Number(process.env.AITHER_PG_PORT ?? 5432),
  database: process.env.AITHER_PG_DATABASE ?? "aither",
  user: process.env.AITHER_PG_USER ?? "aither",
  password: process.env.AITHER_PG_PASSWORD ?? "",
  dimensions: 8,
  write_policy: "outbox",
  outbox: { path: `/tmp/aithertest-persistence-${name}-outbox.json` },
});
const runtime = await createRuntime({
  chat: fakeProvider([{ content: "Stored." }]),
  embedding: { provider: "fake", dimensions: 8 },
  vector_store: pgFor("vector"),
  session_store: pgFor("session"),
  aitherons_enabled: true,
});
try {
  await runtime.start();
  await runtime.indexDocuments([{ id: "persistence-typed", text: "typed persistence" }]);
  const statuses = await runtime.persistenceStatus();
  console.log("statuses=" + JSON.stringify(statuses));
  const entries = Object.entries(statuses);
  if (entries.length === 0) throw new Error("persistenceStatus returned no stores");
  for (const [name, status] of entries) {
    for (const field of ["pending", "failed", "bytes"]) {
      if (typeof status[field] !== "number" || status[field] < 0) {
        throw new Error(`status ${name}.${field} is not a non-negative number: ${JSON.stringify(status)}`);
      }
    }
    if (!("last_error" in status) && status.failed > 0) {
      throw new Error(`status ${name} has failures but no last_error field`);
    }
  }
  const retry = await runtime.retryPersistence();
  console.log("retry=" + JSON.stringify(retry));
  const forced = await runtime.retryPersistence({ force: true });
  console.log("retryForced=" + JSON.stringify(forced));
  for (const [name, result] of Object.entries(forced)) {
    for (const field of ["attempted", "delivered", "remaining"]) {
      if (typeof result[field] !== "number" || result[field] < 0) {
        throw new Error(`retry ${name}.${field} is not a non-negative number: ${JSON.stringify(result)}`);
      }
    }
    if (result.delivered > result.attempted) {
      throw new Error(`retry ${name} delivered more than attempted`);
    }
  }
  console.log("PASS persistence-typed-test");
} finally {
  await runtime.close();
}
