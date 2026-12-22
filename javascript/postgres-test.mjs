import { createRuntime, fakeProvider } from "@aither-runtime/sdk-js";

// Needs a candidate build or a release with PostgreSQL out of the box,
// plus AITHER_PG_* in the environment.
if (process.env.AITHERTEST_CANDIDATE !== "1") {
  console.log("SKIP postgres-test: set AITHERTEST_CANDIDATE=1 with a candidate build and AITHER_PG_* set");
  process.exit(0);
}
const pg = {
  provider: "postgres",
  host: process.env.AITHER_PG_HOST ?? "127.0.0.1",
  port: Number(process.env.AITHER_PG_PORT ?? 5432),
  database: process.env.AITHER_PG_DATABASE ?? "aither",
  user: process.env.AITHER_PG_USER ?? "aither",
  password: process.env.AITHER_PG_PASSWORD ?? "",
  dimensions: 8,
};
const runtime = await createRuntime({
  chat: fakeProvider([{ content: "Stored in PostgreSQL." }]),
  embedding: { provider: "fake", dimensions: 8 },
  vector_store: pg,
  session_store: pg,
  aitherons_enabled: true,
});
try {
  await runtime.start();
  await runtime.indexDocuments([{ id: "pg-intro", text: "Aither runs on PostgreSQL" }]);
  const matches = await runtime.retrieve("Aither runs on PostgreSQL", { limit: 1 });
  console.log("match=" + matches[0].document.id);
  const agent = await runtime.createAitheron({ name: "pg", sessionId: "aithertest-pg-1" });
  console.log((await agent.chat({ role: "user", content: "Hello" })).message.content);
  await agent.close();
  console.log("PASS postgres-test");
} finally {
  await runtime.close();
}
