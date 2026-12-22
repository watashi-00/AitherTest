import { createRuntime } from "@aither-runtime/sdk-js";

// Real Ollama tool test. Model from AITHER_MODEL, default llama3.2:latest.
const model = process.env.AITHER_MODEL ?? "llama3.2:latest";
const runtime = await createRuntime(
  { chat: { provider: "ollama", model }, timeout: 120 },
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
  const numGpu = process.env.AITHER_NUM_GPU;
  const response = await runtime.chat(
    [{ role: "user", content: "Use the get_weather tool for Springfield and tell me the temperature." }],
    numGpu === undefined ? {} : { num_gpu: Number(numGpu) },
  );
  console.log("finish=" + response.finish_reason);
  console.log("content=[" + response.message.content + "]");
} finally {
  await runtime.close();
}
