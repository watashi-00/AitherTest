import { createRuntime, fakeProvider } from "@aither-runtime/sdk-js";

// Candidate-only consumer test for the performance and adoption delta
// (#373, #374): sustained turn replacement under a small concurrency
// bound must not fail with transport QUEUE_FULL, and transported
// arrays (usage snapshot) must stay arrays. Run against a local
// candidate build, not the published packages. The pool headroom and
// shared array metatable themselves are gated deterministically by
// tests/runtime/lua/runtime/perf_budget_test.lua in the Aither tree.

function check(condition, message) {
  if (!condition) throw new Error("perf-adoption-delta-test: " + message);
}

const script = Array.from({ length: 80 }, () => ({ content: "delta ok" }));
const runtime = await createRuntime({
  chat: fakeProvider(script),
  concurrency: { max_in_flight: 2, max_queued: 16, worker_count: 2 },
});
try {
  await runtime.start();
  for (let i = 0; i < 30; i++) {
    const response = await runtime.chat([{ role: "user", content: "turn " + i }]);
    check(response.message.content === "delta ok", "sequential turn " + i);
  }
  const parallel = await Promise.all(
    Array.from({ length: 20 }, (_, i) =>
      runtime.chat([{ role: "user", content: "parallel " + i }])),
  );
  check(parallel.every((r) => r.message.content === "delta ok"),
    "parallel turns all succeed");
  const snapshot = await runtime.usageSnapshot();
  check(Array.isArray(snapshot.by_provider_model),
    "usage snapshot by_provider_model is an array");
  check(Array.isArray(snapshot.by_aitheron),
    "usage snapshot by_aitheron is an array");
  console.log("PASS perf-adoption-delta-test");
} finally {
  await runtime.close();
}
