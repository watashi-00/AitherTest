import { createRuntime, fakeProvider } from "@aither-runtime/sdk-js";

// Candidate-only consumer test for the final 0.9.0 delta after the
// RAG rounds: SDK explicit options (#355), chat/provider contracts
// (#359), runtime guards (#360), and extension declaration
// validation in the JavaScript type generator (#361). Run against a
// local candidate build, not the published packages.

function check(condition, message) {
  if (!condition) throw new Error("final-delta-test: " + message);
}

async function expectReject(promise, pattern, message) {
  try {
    await promise;
  } catch (error) {
    check(pattern.test(String(error?.message ?? error)),
      message + " (got: " + String(error?.message ?? error) + ")");
    return error;
  }
  throw new Error("final-delta-test: " + message + " (no rejection)");
}

// Unknown host configuration keys fail naming the key (#360).
await expectReject(
  createRuntime({ timout: 5 }),
  /Unknown host configuration option: timout/,
  "unknown host key must reject");

// Native adapter options combined with a supplied adapter fail
// instead of being silently ignored (#355).
await expectReject(
  createRuntime({}, { adapter: {}, nativeAddonPath: "/tmp/aither_napi.node" }),
  /cannot be combined with a supplied adapter/,
  "adapter plus native options must reject");

const runtime = await createRuntime(
  {
    chat: fakeProvider([
      { content: "", tool_calls: [{ name: "get_weather", arguments: { city: "Springfield" } }] },
      { content: "It is 18C in Springfield." },
      { content: "second run ok" },
    ]),
    aitherons_enabled: true,
    max_resident_aitherons: 2,
  },
  {
    tools: [
      {
        name: "get_weather",
        description: "Get the weather for a city",
        inputSchema: {
          type: "object",
          properties: { city: { type: "string" } },
          required: ["city"],
        },
        timeoutMs: 5000,
        async handler() {
          return { temperature_celsius: 18 };
        },
      },
    ],
  },
);
try {
  await runtime.start();

  // Unknown Aitheron configuration option rejects (#360).
  await expectReject(
    runtime.createAitheron({ name: "bad", instruction: "be nice" }),
    /Unknown Aitheron configuration option: instruction/,
    "unknown Aitheron option must reject");

  // Agent policy keys inside chatOptions reject (#360).
  await expectReject(
    runtime.runAgent([{ role: "user", content: "go" }],
      { chatOptions: { max_steps: 99 } }),
    /agent run option/,
    "chatOptions agent key must reject");

  // Retrieve limit is required (#353/#355).
  await expectReject(runtime.retrieve("hello", {}), /limit is required/,
    "retrieve without limit must reject");

  // Audio parts outside wav/mp3 fail central validation (#359).
  await expectReject(
    runtime.chat([{
      role: "user",
      content: [
        { type: "text", text: "listen" },
        { type: "audio", media_type: "audio/ogg", data: "AAAA" },
      ],
    }]),
    /invalid_content|audio/,
    "audio/ogg part must reject");

  // Throwing onEvent observer is isolated and step_started is
  // delivered before the run completes (#360).
  const events = [];
  const result = await runtime.runAgent(
    [{ role: "user", content: "Weather in Springfield?" }],
    {
      maxSteps: 6,
      onEvent: (event) => {
        events.push(event.type);
        throw new Error("observer boom");
      },
    },
  );
  check(result.stopReason === "completed",
    "throwing observer must not fail the run, got " + result.stopReason);
  check(result.response.message.content.includes("18C"),
    "agent result content mismatch");
  check(events[0] === "step_started",
    "first observer event must be step_started, got " + events.join(","));

  // Batch capacity: exactly fitting the cap succeeds (#360).
  if (typeof runtime.createAitherons === "function") {
    const batch = await runtime.createAitherons([
      { name: "delta-one" },
      { name: "delta-two" },
    ]);
    check(Array.isArray(batch) && batch.length === 2,
      "exact-fit batch must create both Aitherons");
  } else {
    await runtime.createAitheron({ name: "delta-one" });
    await runtime.createAitheron({ name: "delta-two" });
  }
  console.log("PASS final-delta-test");
} finally {
  await runtime.close();
}

// Provider connection failure names the host and the next step
// (#355). Port 1 on loopback refuses immediately.
const offline = await createRuntime({
  chat: { provider: "ollama", model: "llama3.2:1b", base_url: "http://127.0.0.1:1" },
  timeout: 5,
});
try {
  await offline.start();
  const error = await expectReject(
    offline.chat([{ role: "user", content: "hi" }]),
    /127\.0\.0\.1:1/,
    "connection failure must name the configured host");
  check(/Check that the provider is running/.test(error.message),
    "connection failure must name the next step, got: " + error.message);
  console.log("PASS final-delta-test connection error");
} finally {
  await offline.close();
}

// Extension declaration validation and load rollback (#361).
{
  const { generateExtensionTypes } = await import("@aither-runtime/sdk-js");
  let declarationRejected = false;
  try {
    generateExtensionTypes("example.bad", {
      broken: {
        params: { values: { type: "array" } },
        returns: { type: "table", fields: { ok: { type: "boolean" } } },
      },
    }, "BadExtension");
  } catch (error) {
    declarationRejected = /items|array/.test(String(error.message));
    if (!declarationRejected) console.log("declaration error was:", error.message);
  }
  check(declarationRejected,
    "array without items must fail declaration validation");

  const { mkdtemp, mkdir, writeFile } = await import("node:fs/promises");
  const os = await import("node:os");
  const path = await import("node:path");
  const root = await mkdtemp(path.join(os.tmpdir(), "aither-final-delta-"));
  const extDir = path.join(root, "failing");
  await mkdir(extDir, { recursive: true });
  await writeFile(path.join(extDir, "manifest.lua"), [
    "return {",
    '  name = "example.rollback-failing",',
    '  version = "1.0.0",',
    '  aither_version = "0.9.0",',
    "  compatibility = 1,",
    '  entrypoint = "init"',
    "}",
    "",
  ].join("\n"));
  const failingInit = [
    "return {",
    "  initialize = function(runtime)",
    '    runtime:register_tool({ name = "rollback_tool",',
    '      description = "Registered before initialize fails",',
    '      input_schema = { type = "object", properties = {} },',
    "      handler = function() return {} end })",
    '    error("boom in initialize")',
    "  end",
    "}",
    "",
  ].join("\n");
  await writeFile(path.join(extDir, "init.lua"), failingInit);

  const rollbackRuntime = await createRuntime({
    chat: fakeProvider([{ content: "rollback ok" }]),
  });
  try {
    const failed = await rollbackRuntime.loadExtensions({
      sources: [{ type: "local", path: root }],
      enabled: ["example.rollback-failing"],
    });
    check(failed.some((entry) => entry.name === "example.rollback-failing"
        && entry.state === "FAILED"
        && /boom in initialize/.test(entry.error ?? "")),
      "failing extension load must report FAILED with the cause, got "
        + JSON.stringify(failed));
    // Fix the cause and retry the same load: no partial
    // registration may remain from the failed attempt.
    await writeFile(path.join(extDir, "init.lua"), [
      "return {",
      "  initialize = function(runtime)",
      '    runtime:register_tool({ name = "rollback_tool",',
      '      description = "Registered on retry",',
      '      input_schema = { type = "object", properties = {} },',
      "      handler = function() return {} end })",
      "  end",
      "}",
      "",
    ].join("\n"));
    const loaded = await rollbackRuntime.loadExtensions({
      sources: [{ type: "local", path: root }],
      enabled: ["example.rollback-failing"],
    });
    check(loaded.some((entry) => entry.name === "example.rollback-failing"),
      "retry after rollback must load the extension");
    await rollbackRuntime.start();
    const response = await rollbackRuntime.chat([
      { role: "user", content: "hi" },
    ]);
    check(response.message.content.includes("rollback ok"),
      "runtime must work after rollback retry");
    console.log("PASS final-delta-test extension rollback");
  } finally {
    await rollbackRuntime.close();
  }
}
