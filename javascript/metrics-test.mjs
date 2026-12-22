import { createRuntime, fakeProvider } from "@aither-runtime/sdk-js";

// Official metrics extension installed by aither-cli into ../extensions.
// Load before start so the extension can register its event callback.
const runtime = await createRuntime({
  chat: fakeProvider([{ content: "metrics ok" }]),
});
try {
  const loaded = await runtime.loadExtension(
    new URL("../extensions/metrics/manifest.lua", import.meta.url).pathname,
    { labels: { service: "aithertest" } },
  );
  console.log("loaded=", loaded);
  await runtime.start();
  const response = await runtime.chat([{ role: "user", content: "Hello metrics" }]);
  console.log("content=[" + response.message.content + "]");
  const config = await runtime.invokeExtension("dev.aither.metrics", "config", {});
  console.log("config=", config);
  const rendered = await runtime.invokeExtension("dev.aither.metrics", "render", {});
  console.log("render=", rendered);
  if (config.registered !== true) throw new Error("metrics extension did not register");
  if (!rendered.body.includes("aither_events_total") || !rendered.body.includes("aithertest")) {
    throw new Error("render missing event series or label");
  }
  console.log("PASS metrics-test");
} finally {
  await runtime.close();
}
