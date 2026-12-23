import { createRuntime, fakeProvider } from "@aither-runtime/sdk-js";
// usage: node pg-auth-probe.mjs <label> <ssl:true|false> [cafile]
// Connection settings come from AITHER_PG_* like the other PostgreSQL
// tests, except the port defaults to 55432, the disposable probe server.
// Prints "<label> OK ..." or "<label> ERROR ..." and exits 0 either way,
// so a scenario matrix can run every case.
const [label, sslArg, cafile] = process.argv.slice(2);
const pg = {
  provider: "postgres",
  host: process.env.AITHER_PG_HOST ?? "127.0.0.1",
  port: Number(process.env.AITHER_PG_PORT ?? 55432),
  database: process.env.AITHER_PG_DATABASE ?? "aither",
  user: process.env.AITHER_PG_USER ?? "aither",
  password: process.env.AITHER_PG_PASSWORD ?? "",
  dimensions: 8, ssl: sslArg === "true",
};
if (cafile) pg.ssl_ca_file = cafile;
const runtime = await createRuntime({
  chat: fakeProvider([{ content: "Stored in PostgreSQL." }]),
  embedding: { provider: "fake", dimensions: 8 },
  vector_store: pg, session_store: pg, aitherons_enabled: true,
});
try {
  await runtime.start();
  await runtime.indexDocuments([{ id: "pg-auth", text: "auth probe" }]);
  const m = await runtime.retrieve("auth probe", { limit: 1 });
  console.log(label + " OK match=" + m[0].document.id);
} catch (e) {
  console.log(label + " ERROR " + String(e && e.message || e).slice(0, 400));
} finally { try { await runtime.close(); } catch {} }
