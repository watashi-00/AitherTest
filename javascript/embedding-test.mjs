import { createRuntime } from "@aither-runtime/sdk-js";

const runtime = await createRuntime({
  embedding: { provider: "fake", dimensions: 8 },
  vector_store: { provider: "memory" },
});
try {
  await runtime.start();
  const embedding = await runtime.embed("Aither is an embeddable runtime");
  console.log("model=" + embedding.model, "dimensions=" + embedding.vector.length);
  await runtime.indexDocuments([
    { id: "intro", text: "Aither is an embeddable AI runtime" },
    { id: "other", text: "Cooking rice takes water and heat" },
  ]);
  const matches = await runtime.retrieve("Aither is an embeddable AI runtime", { limit: 2 });
  for (const match of matches) console.log("match=" + match.document.id, "score=" + match.score);
  if (matches[0]?.document.id !== "intro") throw new Error("relevant document not first");
  console.log("PASS embedding-test");
} finally {
  await runtime.close();
}
