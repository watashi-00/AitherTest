import path from "node:path";
import { fileURLToPath } from "node:url";

import { createRuntime, fakeProvider } from "@aither-runtime/sdk-js";

// Dependency and multi-module proof with the extensions-typed fixtures
// from the Aither repo: the base implements greet in an internal module
// (example_typed_base/greeting.lua) and the dependent requires the base
// and calls it through runtime:invoke_extension. Loaded through
// loadExtensions, called through runtime.extensionInterface. Pass the
// fixtures directory as the first argument, or keep the candidate clone
// at ../../Aither-typed-ext.
const here = path.dirname(fileURLToPath(import.meta.url));
const fixtures = process.argv[2] ?? path.join(
  here, "..", "..", "Aither-typed-ext",
  "tests", "fixtures", "extensions-typed");

const runtime = await createRuntime({
  chat: fakeProvider([{ content: "typed fixtures ok" }]),
});
try {
  const loaded = await runtime.loadExtensions({
    sources: [{ type: "local", path: fixtures }],
    enabled: ["example.typed-base", "example.typed-dependent"],
  });
  console.log("loaded=", loaded.map((entry) => entry.name));
  await runtime.start();

  const base = runtime.extensionInterface("example.typed-base");
  const greeted = await base.greet({ name: "Watashi", excited: true });
  console.log("greet=", greeted);
  if (greeted.greeting !== "Hello, Watashi!"
      || !greeted.tags.includes("multi-module")) {
    throw new Error("unexpected greet result: " + JSON.stringify(greeted));
  }

  const counted = await base.count({ n: 3 });
  console.log("count=", counted);
  if (counted.n !== 3) {
    throw new Error("unexpected count result: " + JSON.stringify(counted));
  }

  const dependent = runtime.extensionInterface("example.typed-dependent");
  const viaBase = await dependent.greet_via_base({ name: "base" });
  console.log("greet_via_base=", viaBase);
  if (viaBase.greeting !== "Hello, base!") {
    throw new Error(
      "unexpected greet_via_base result: " + JSON.stringify(viaBase));
  }

  // Argument outside the declaration: the error must name the function
  // and the field.
  let argumentError = "";
  try {
    await base.greet({ name: 42 });
  } catch (error) {
    argumentError = String(error?.message ?? error);
  }
  console.log("argument error:", argumentError);
  if (!argumentError.includes("greet") || !argumentError.includes("name")) {
    throw new Error(
      "argument error does not name function and field: " + argumentError);
  }

  let undeclaredError = "";
  try {
    await base.greet({ name: "x", bogus: true });
  } catch (error) {
    undeclaredError = String(error?.message ?? error);
  }
  console.log("undeclared error:", undeclaredError);
  if (!undeclaredError.includes("greet")
      || !undeclaredError.includes("bogus")) {
    throw new Error(
      "undeclared error does not name function and field: "
        + undeclaredError);
  }

  // Return value violating the declaration.
  let returnError = "";
  try {
    await base.mismatch();
  } catch (error) {
    returnError = String(error?.message ?? error);
  }
  console.log("return error:", returnError);
  if (!returnError.includes("mismatch") || !returnError.includes("count")) {
    throw new Error(
      "return error does not name function and field: " + returnError);
  }

  // Fractional value in the bounded integer field: the error must name
  // the function and the field.
  let fractionalError = "";
  try {
    await base.count({ n: 1.5 });
  } catch (error) {
    fractionalError = String(error?.message ?? error);
  }
  console.log("fractional error:", fractionalError);
  if (!fractionalError.includes("count")
      || !fractionalError.includes("n")) {
    throw new Error(
      "fractional error does not name function and field: "
        + fractionalError);
  }

  let boundsError = "";
  try {
    await base.count({ n: 11 });
  } catch (error) {
    boundsError = String(error?.message ?? error);
  }
  console.log("bounds error:", boundsError);
  if (!boundsError.includes("count") || !boundsError.includes("n")) {
    throw new Error(
      "bounds error does not name function and field: " + boundsError);
  }

  console.log("PASS typed-fixtures-test");
} finally {
  await runtime.close();
}
