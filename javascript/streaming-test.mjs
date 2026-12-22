import { createRuntime, fakeProvider } from "@aither-runtime/sdk-js";

const runtime = await createRuntime({
  chat: fakeProvider([{ deltas: ["1", "\n\n", "2", "\n\n", "3"], content: "1\n\n2\n\n3" }]),
});
try {
  await runtime.start();
  let joined = "";
  for await (const event of await runtime.chatStream([{ role: "user", content: "Count" }])) {
    console.log("event=" + event.type, "content=[" + (event.content ?? "") + "]");
    if (event.type === "delta") joined += event.content;
  }
  if (joined !== "1\n\n2\n\n3") throw new Error("unexpected joined deltas");
  console.log("PASS streaming-test");
} finally {
  await runtime.close();
}
