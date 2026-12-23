import { createRuntime, fakeProvider } from "@aither-runtime/sdk-js";

const runtime = await createRuntime(
  {
    chat: fakeProvider([
      { content: "", tool_calls: [{ name: "get_weather", arguments: { city: "Springfield" } }] },
      { content: "It is 18C in Springfield." },
    ]),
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
        async handler(args) {
          console.log("TOOL CALLED:", args);
          return { temperature_celsius: 18 };
        },
      },
    ],
  },
);
try {
  await runtime.start();
  const result = await runtime.runAgent(
    [{ role: "user", content: "Weather in Springfield?" }],
    { maxSteps: 6, maxToolCalls: 10, maxDurationMs: 30000 },
  );
  console.log("stopReason=" + result.stopReason);
  console.log("content=[" + result.response.message.content + "]");
  if (result.stopReason !== "completed"
      || !result.response.message.content.includes("18C")) {
    throw new Error("unexpected agent result");
  }
  console.log("PASS agent-loop-test");
} finally {
  await runtime.close();
}
