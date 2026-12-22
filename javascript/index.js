import { createRuntime, fakeProvider } from "@aither-runtime/sdk-js";

const runtime = await createRuntime(
  {
    chat: fakeProvider([
      { content: "", tool_calls: [{ name: "get_weather", arguments: { city: "Springfield" } }] },
      { content: "It is 18C in Springfield.", match_contains: "18" },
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
  const response = await runtime.chat([
    { role: "user", content: "Weather in Springfield?" },
  ]);
  console.log("finish=" + response.finish_reason);
  console.log("content=[" + response.message.content + "]");
  if (!response.message.content.includes("18C")) throw new Error("unexpected content");
  console.log("PASS index.js");
} finally {
  await runtime.close();
}
