import { mkdir, writeFile } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

import {
  createRuntime,
  fakeProvider,
  generateExtensionTypes,
} from "@aither-runtime/sdk-js";

// Main metrics test: typed calls into the official metrics extension
// 0.2.0 installed in ../extensions, loaded before start so it can
// register its event callback. The handle comes from
// runtime.extensionInterface, built from the declaration captured at
// load; generateExtensionTypes emits the matching .d.ts under
// generated/, checked below. Needs a candidate SDK with typed
// extension functions; the published 0.7.0 does not have them yet.
const here = path.dirname(fileURLToPath(import.meta.url));
const runtime = await createRuntime({
  chat: fakeProvider([{ content: "metrics ok" }]),
});
try {
  const loaded = await runtime.loadExtensions({
    sources: [
      { type: "local", path: path.join(here, "..", "extensions") },
    ],
    enabled: ["dev.aither.metrics"],
    config: {
      "dev.aither.metrics": { labels: { service: "aithertest" } },
    },
  });
  console.log("loaded=", loaded.map((entry) => entry.name));
  await runtime.start();
  const response = await runtime.chat([
    { role: "user", content: "Hello metrics" },
  ]);
  console.log("content=[" + response.message.content + "]");

  const declaration = runtime.extensionDeclaration("dev.aither.metrics");
  if (!declaration) throw new Error("no declaration captured for metrics");
  console.log("declared functions=", Object.keys(declaration).sort());

  const types = generateExtensionTypes(
    "dev.aither.metrics",
    declaration,
    "MetricsExtension",
  );
  const generatedDir = path.join(here, "generated");
  await mkdir(generatedDir, { recursive: true });
  const typesFile = path.join(generatedDir, "metrics.d.ts");
  await writeFile(typesFile, types);
  console.log("wrote", typesFile);
  console.log(types);
  for (const expected of [
    "export interface MetricsExtension {",
    "config(): Promise<ConfigResult>;",
    "record(params: RecordParams): Promise<RecordResult>;",
    "render(params: RenderParams): Promise<RenderResult>;",
    "snapshot(params: SnapshotParams): Promise<SnapshotResult>;",
    "now?: number;",
    "body: string;",
    "content_type: string;",
    "labels: Record<string, string>;",
    "collectors: Record<string, boolean>;",
    "recorded: boolean;",
    "duration_ms?: number;",
    "prompt_tokens?: number;",
    "port: number;",
    "recorded_events: number;",
    "export interface Event {",
    "export interface Cost {",
    "export interface Usage {",
    "event: Event;",
    "cost?: Cost;",
    "usage?: Usage;",
  ]) {
    if (!types.includes(expected)) {
      throw new Error("generated .d.ts missing: " + expected);
    }
  }

  const metrics = runtime.extensionInterface("dev.aither.metrics");

  const config = await metrics.config();
  console.log("config=", config);
  if (config.registered !== true) {
    throw new Error("metrics extension did not register");
  }
  if (config.port < 1 || config.port > 65535) {
    throw new Error("config port outside declared bounds: " + config.port);
  }
  if (config.labels.service !== "aithertest") {
    throw new Error("config labels missing service=aithertest");
  }

  const recorded = await metrics.record({
    event: {
      type: "chat",
      operation: "chat",
      outcome: "success",
      provider: "fake",
      model: "fake-model",
      duration_ms: 12.5,
      usage: { prompt_tokens: 5, completion_tokens: 3, total_tokens: 8 },
      cost: { amount: 0.01, currency: "USD" },
    },
  });
  console.log("record=", recorded);
  if (recorded.recorded !== true) {
    throw new Error("manual record was not recorded: " + recorded.reason);
  }

  const snapshot = await metrics.snapshot({});
  console.log("snapshot registered=", snapshot.registered,
    "recorded_events=", snapshot.recorded_events,
    "series_count=", snapshot.series_count,
    "events=", snapshot.events.length,
    "tokens=", snapshot.tokens.length,
    "cost=", snapshot.cost.length,
    "duration=", snapshot.duration.length);
  if (snapshot.registered !== true || snapshot.recorded_events < 1) {
    throw new Error("snapshot missing registered events");
  }

  const rendered = await metrics.render({});
  console.log("render content_type=", rendered.content_type,
    "endpoint=", rendered.endpoint,
    "registered=", rendered.registered);
  console.log(rendered.body);
  if (!rendered.body.includes("aither_events_total")
      || !rendered.body.includes("aithertest")) {
    throw new Error("render missing event series or label");
  }

  // Argument outside the declaration: the error must name the function
  // and the field.
  let argumentError = "";
  try {
    await metrics.render({ now: "not a number" });
  } catch (error) {
    argumentError = String(error?.message ?? error);
  }
  console.log("argument error:", argumentError);
  if (!argumentError.includes("render") || !argumentError.includes("now")) {
    throw new Error(
      "argument error does not name function and field: " + argumentError);
  }

  let undeclaredError = "";
  try {
    await metrics.render({ bogus: true });
  } catch (error) {
    undeclaredError = String(error?.message ?? error);
  }
  console.log("undeclared error:", undeclaredError);
  if (!undeclaredError.includes("render")
      || !undeclaredError.includes("bogus")) {
    throw new Error(
      "undeclared error does not name function and field: "
        + undeclaredError);
  }

  // Fractional value in an integer field: the error must name the
  // function and the field.
  let fractionalError = "";
  try {
    await metrics.record({
      event: { type: "chat", usage: { prompt_tokens: 1.5 } },
    });
  } catch (error) {
    fractionalError = String(error?.message ?? error);
  }
  console.log("fractional error:", fractionalError);
  if (!fractionalError.includes("record")
      || !fractionalError.includes("prompt_tokens")) {
    throw new Error(
      "fractional error does not name function and field: "
        + fractionalError);
  }

  // Declared functions only run through the typed handle: the
  // undeclared escape hatches reject them by name and point at
  // extensionInterface, and the generic invoke is not an extension
  // dispatch path.
  let escapeHatchError = "";
  try {
    await runtime.invokeUndeclaredExtensionOperation(
      "dev.aither.metrics", "render", {});
  } catch (error) {
    escapeHatchError = String(error?.message ?? error);
  }
  console.log("escape hatch error:", escapeHatchError);
  if (!escapeHatchError.includes("dev.aither.metrics.render")
      || !escapeHatchError.includes("declared function")
      || !escapeHatchError.includes("extensionInterface")) {
    throw new Error(
      "escape hatch error does not name the declared function and "
        + "extensionInterface: " + escapeHatchError);
  }

  let capabilityError = "";
  try {
    await runtime.invokeUndeclaredExtensionCapabilityOperation(
      "metrics", "dev.aither.metrics", "config", {});
  } catch (error) {
    capabilityError = String(error?.message ?? error);
  }
  console.log("capability escape hatch error:", capabilityError);
  if (!capabilityError.includes("dev.aither.metrics.config")
      || !capabilityError.includes("declared function")
      || !capabilityError.includes("extensionInterface")) {
    throw new Error(
      "capability escape hatch error does not name the declared "
        + "function and extensionInterface: " + capabilityError);
  }

  let genericError = "";
  try {
    await runtime.invoke(
      "invoke_extension", ["dev.aither.metrics", "config", {}]);
  } catch (error) {
    genericError = String(error?.message ?? error);
  }
  console.log("generic invoke error:", genericError);
  if (!genericError.includes("extensionInterface")
      || !genericError.includes("invokeUndeclaredExtensionOperation")) {
    throw new Error(
      "generic invoke error does not name the typed path: "
        + genericError);
  }

  console.log("PASS metrics-test");
} finally {
  await runtime.close();
}
