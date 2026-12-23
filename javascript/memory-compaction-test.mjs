import { createRuntime, fakeProvider } from "@aither-runtime/sdk-js";

const runtime = await createRuntime({
  chat: fakeProvider([{ content: "Noted." }, { content: "Still noted." }]),
  embedding: { provider: "fake", dimensions: 8 },
  vector_store: { provider: "memory" },
  session_store: { provider: "memory" },
  aitherons_enabled: true,
});
try {
  await runtime.start();
  const agent = await runtime.createAitheron({
    name: "support",
    instructions: "Answer briefly.",
    sessionId: "aithertest-memory-1",
    contextBudget: 2000,
    compaction: { summarization: "deterministic", keepRecentTurns: 2 },
    memory: { writePolicy: "explicit", retrieveLimit: 3 },
  });
  const id = await agent.remember("The deploy window is Friday afternoon");
  console.log("remembered=" + id);
  if (!id) throw new Error("remember returned no id");
  const response = await agent.chat({ role: "user", content: "When is the deploy window?" });
  console.log(response.message.content);
  console.log("snapshot=", JSON.stringify(await agent.contextUsageSnapshot()));
  await agent.close();
  await runtime.deleteAitheronSession("aithertest-memory-1");
  console.log("PASS memory-compaction-test");
} finally {
  await runtime.close();
}
