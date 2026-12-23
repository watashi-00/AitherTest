import { createRuntime } from "@aither-runtime/sdk-js";
import { readFile } from "node:fs/promises";

// Real multimodal test against a vision model in Ollama, model from
// AITHER_VISION_MODEL, default moondream:latest.
const model = process.env.AITHER_VISION_MODEL ?? "moondream:latest";
const image = await readFile(new URL("./assets/scene.png", import.meta.url));
const runtime = await createRuntime({ chat: { provider: "ollama", model }, timeout: 180 });
try {
  await runtime.start();
  const response = await runtime.chat([
    {
      role: "user",
      content: [
        { type: "text", text: "Describe this image in one sentence." },
        { type: "image", media_type: "image/png", data: image.toString("base64") },
      ],
    },
  ]);
  console.log("content=[" + response.message.content + "]");
} finally {
  await runtime.close();
}
