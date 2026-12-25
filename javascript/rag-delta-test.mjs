import http from "node:http";
import { createRuntime } from "@aither-runtime/sdk-js";

// Candidate-only consumer test for the RAG delta after 0.8.0:
// chunking and metadata filter, inclusive min_score, embeddings
// through openai_compatible against a local server, embedding
// migration and reindex, and AbortSignal cancellation. The
// migration section needs the disposable PostgreSQL opt-in
// (AITHERTEST_POSTGRES=1 with AITHER_PG_* set), like postgres-test.

function check(condition, message) {
  if (!condition) throw new Error("rag-delta-test: " + message);
}

// Minimal OpenAI-compatible embedding server: GET /v1/models and
// POST /v1/embeddings with a tolerant envelope (no response model,
// no per-item index), vectors derived from word counts.
function startEmbeddingServer(delayMillis = 0) {
  const state = { requests: 0, disconnects: 0 };
  const vectorFor = (text) => {
    const alpha = text.split("alpha").length - 1;
    const beta = text.split("beta").length - 1;
    const norm = Math.sqrt(alpha * alpha + beta * beta + 1);
    return [alpha / norm, beta / norm, 1 / norm,
      text.length / (text.length + 10)];
  };
  const server = http.createServer((request, response) => {
    const send = (payload) => {
      if (response.writableEnded) return;
      response.writeHead(200, { "content-type": "application/json" });
      response.end(JSON.stringify(payload));
    };
    if (request.url === "/v1/models") {
      send({ data: [{ id: "local-embed" }] });
      return;
    }
    if (request.url !== "/v1/embeddings") {
      response.writeHead(404).end();
      return;
    }
    state.requests += 1;
    let body = "";
    request.on("data", (chunk) => { body += chunk; });
    request.on("end", () => {
      const parsed = JSON.parse(body);
      const inputs = Array.isArray(parsed.input)
        ? parsed.input : [parsed.input];
      const answer = () => send({
        data: inputs.map((input) => ({ embedding: vectorFor(input) })),
      });
      if (delayMillis > 0) {
        const timer = setTimeout(answer, delayMillis);
        response.on("close", () => {
          if (!response.writableEnded) {
            state.disconnects += 1;
            clearTimeout(timer);
          }
        });
      } else {
        answer();
      }
    });
  });
  return new Promise((resolve) => {
    server.listen(0, "127.0.0.1", () => resolve({
      state,
      baseUrl: `http://127.0.0.1:${server.address().port}/v1`,
      close: () => new Promise((done) => server.close(done)),
    }));
  });
}

async function chunkingFilterAndMinScore() {
  const runtime = await createRuntime({
    embedding: { provider: "fake", dimensions: 8 },
    vector_store: { provider: "memory" },
  });
  try {
    await runtime.start();
    const longText = "alpha bravo charlie delta echo foxtrot golf "
      + "hotel india juliet kilo lima mike november oscar papa";
    const indexed = await runtime.indexDocuments([
      { id: "doc-a", text: longText, metadata: { tenant: "a" } },
      { id: "doc-b", text: longText, metadata: { tenant: "b" } },
    ], { chunking: { max_chars: 40, overlap_chars: 8 },
      embedding_batch_size: 2 });
    check(indexed > 2, "chunked indexing returns the chunk count");
    const filtered = await runtime.retrieve("alpha bravo",
      { limit: 50, filter: { tenant: "a" } });
    check(filtered.length > 0, "filter returns matches");
    for (const match of filtered) {
      check(match.document.metadata.tenant === "a",
        "filter keeps only tenant a");
      check(match.document.id.startsWith("doc-a#chunk-"),
        "chunk ids carry the source id: " + match.document.id);
      check(match.document.metadata.aither_source_id === "doc-a",
        "chunk metadata carries aither_source_id");
    }
    // Inclusive threshold: min_score equal to a returned score keeps
    // that result, above the top score keeps nothing.
    const boundary = filtered[filtered.length - 1].score;
    const thresholded = await runtime.retrieve("alpha bravo",
      { limit: 50, filter: { tenant: "a" }, min_score: boundary });
    check(thresholded.length === filtered.length,
      "min_score is inclusive at the boundary score");
    const globalTop = (await runtime.retrieve("alpha bravo",
      { limit: 50 }))[0].score;
    const none = await runtime.retrieve("alpha bravo",
      { limit: 50, min_score: globalTop + 0.5 });
    check(none.length === 0, "min_score above every score returns nothing");
    // Unknown retrieve options fail explicitly instead of being ignored.
    let rejected = false;
    try {
      await runtime.retrieve("alpha", { limit: 1, bogus_option: 1 });
    } catch {
      rejected = true;
    }
    check(rejected, "unknown retrieve option is rejected");
    // Reindexing a shorter document removes its stale chunks.
    const reindexed = await runtime.indexDocuments([
      { id: "doc-a", text: "alpha", metadata: { tenant: "a" } },
    ], { chunking: { max_chars: 40, overlap_chars: 8 } });
    check(reindexed === 1, "short document indexes as one chunk");
    const after = await runtime.retrieve("alpha",
      { limit: 50, filter: { tenant: "a" } });
    check(after.length === 1,
      "stale chunks are removed on reindex, got " + after.length);
    console.log("chunking/filter/min_score indexed=" + indexed
      + " filtered=" + filtered.length);
  } finally {
    await runtime.close();
  }
}

async function openAiCompatibleEmbeddings() {
  const server = await startEmbeddingServer();
  try {
    const runtime = await createRuntime({
      embedding: { provider: "openai_compatible", model: "local-embed",
        base_url: server.baseUrl },
      vector_store: { provider: "memory" },
    });
    try {
      await runtime.start();
      const embedding = await runtime.embed("alpha alpha alpha");
      // The server omits the response model and per-item index; the
      // configured model is the fallback.
      check(embedding.model === "local-embed",
        "model falls back to the configured model");
      check(embedding.vector.length === 4, "four dimensions");
      await runtime.indexDocuments([
        { id: "alpha-doc", text: "alpha alpha alpha" },
        { id: "beta-doc", text: "beta beta" },
      ]);
      const matches = await runtime.retrieve("alpha alpha alpha",
        { limit: 2 });
      check(matches[0].document.id === "alpha-doc",
        "compatible embeddings rank the matching document first");
      console.log("openai_compatible embed+retrieve ok, requests="
        + server.state.requests);
    } finally {
      await runtime.close();
    }
    // A configured dimension the server does not honor fails
    // explicitly instead of indexing a different space.
    const mismatched = await createRuntime({
      embedding: { provider: "openai_compatible", model: "local-embed",
        base_url: server.baseUrl, dimensions: 99 },
      vector_store: { provider: "memory" },
    });
    try {
      await mismatched.start();
      let failed = false;
      try {
        await mismatched.embed("alpha");
      } catch (error) {
        failed = true;
        console.log("dimensions mismatch error: "
          + String(error.message).split("\n")[0]);
      }
      check(failed, "dimension mismatch fails explicitly");
    } finally {
      await mismatched.close();
    }
  } finally {
    await server.close();
  }
}

async function cancellation() {
  const server = await startEmbeddingServer(5000);
  try {
    const runtime = await createRuntime({
      embedding: { provider: "openai_compatible", model: "local-embed",
        base_url: server.baseUrl },
      vector_store: { provider: "memory" },
    });
    try {
      await runtime.start();
      const controller = new AbortController();
      const started = Date.now();
      const pending = runtime.embed("slow",
        { signal: controller.signal });
      setTimeout(() => controller.abort(), 300);
      let aborted = false;
      try {
        await pending;
      } catch (error) {
        aborted = error.name === "AbortError";
        console.log("embed abort error name=" + error.name);
      }
      check(aborted, "AbortSignal cancels the in-flight embed");
      check(Date.now() - started < 4000,
        "cancellation interrupts instead of waiting out the delay");
      const indexController = new AbortController();
      const indexStarted = Date.now();
      const pendingIndex = runtime.indexDocuments(
        [{ id: "slow-doc", text: "slow" }], {},
        { signal: indexController.signal });
      setTimeout(() => indexController.abort(), 300);
      let indexAborted = false;
      try {
        await pendingIndex;
      } catch (error) {
        indexAborted = error.name === "AbortError";
        console.log("index abort error name=" + error.name);
      }
      check(indexAborted, "AbortSignal cancels in-flight indexing");
      check(Date.now() - indexStarted < 4000,
        "indexing cancellation interrupts the provider call");
      console.log("cancellation requests=" + server.state.requests
        + " disconnects=" + server.state.disconnects);
    } finally {
      await runtime.close();
    }
  } finally {
    await server.close();
  }
}

function pgStore(table, dimensions) {
  return {
    provider: "postgres",
    host: process.env.AITHER_PG_HOST ?? "127.0.0.1",
    port: Number(process.env.AITHER_PG_PORT ?? 5432),
    database: process.env.AITHER_PG_DATABASE ?? "aither",
    user: process.env.AITHER_PG_USER ?? "aither",
    password: process.env.AITHER_PG_PASSWORD ?? "",
    table_name: table,
    dimensions,
  };
}

async function migration() {
  if (process.env.AITHERTEST_POSTGRES !== "1") {
    console.log("SKIP rag-delta-test migration: set "
      + "AITHERTEST_POSTGRES=1 with a disposable PostgreSQL and "
      + "AITHER_PG_* set");
    return;
  }
  const suffix = Date.now().toString(36);
  const oldStore = pgStore("rag_delta_js_old_" + suffix, 8);
  const newStore = pgStore("rag_delta_js_new_" + suffix, 16);
  const before = await createRuntime({
    embedding: { provider: "fake", model: "rag-old", dimensions: 8 },
    vector_store: oldStore,
  });
  try {
    await before.start();
    await before.indexDocuments([
      { id: "mig-a", text: "alpha document", metadata: { tenant: "a" } },
      { id: "mig-b", text: "beta document", metadata: { tenant: "b" } },
    ]);
  } finally {
    await before.close();
  }
  const runtime = await createRuntime({
    embedding: { provider: "fake", model: "rag-new", dimensions: 16 },
    vector_store: newStore,
  });
  try {
    await runtime.start();
    const statusOptions = { source: oldStore, batch_size: 1,
      model: "rag-new", dimensions: 16 };
    const options = { ...statusOptions, delete_stale: false };
    const status = await runtime.embeddingIndexStatus(statusOptions);
    check(status.total === 2 && status.stale === 2
      && status.matching === 0,
      "status reports the old entries as stale: "
        + JSON.stringify(status));
    check(status.stale_models.length === 1
      && status.stale_models[0].model === "rag-old"
      && status.stale_models[0].count === 2,
      "stale entries group by old model");
    // Deleting mig-b in the target before migration records a
    // tombstone: the rerun must skip it instead of resurrecting it
    // from the source store.
    await runtime.deleteDocuments(["mig-b"]);
    const result = await runtime.reindexEmbeddings(options);
    check(result.scanned === 2 && result.reindexed === 1
      && result.skipped_tombstoned === 1,
      "reindex migrates mig-a and skips tombstoned mig-b: "
        + JSON.stringify(result));
    const deleted = await runtime.retrieve("beta document",
      { limit: 2, filter: { tenant: "b" } });
    check(deleted.length === 0,
      "tombstoned document stays deleted after migration");
    const matches = await runtime.retrieve("alpha document",
      { limit: 2, filter: { tenant: "a" } });
    check(matches.length === 1 && matches[0].document.id === "mig-a",
      "migrated entries are searchable with their metadata");
    const again = await runtime.reindexEmbeddings();
    check(again.reindexed === 0 && again.skipped_matching === 1,
      "in-place rerun is a no-op: " + JSON.stringify(again));
    // An explicit index clears the tombstone.
    await runtime.indexDocuments([
      { id: "mig-b", text: "beta document", metadata: { tenant: "b" } },
    ]);
    const restored = await runtime.retrieve("beta document",
      { limit: 2, filter: { tenant: "b" } });
    check(restored.length === 1 && restored[0].document.id === "mig-b",
      "explicit index clears the tombstone");
    // Prune inside the retention window removes nothing and the
    // rerun still skips the tombstone; a zero-retention operator
    // prune removes it and the next rerun migrates the ID again.
    await runtime.deleteDocuments(["mig-b"]);
    let pruneStatus = await runtime.embeddingIndexStatus();
    check(pruneStatus.tombstones === 1,
      "status counts the tombstone: " + JSON.stringify(pruneStatus));
    let prune = await runtime.pruneTombstones(
      { retention_seconds: 100000000 });
    check(prune.pruned === 0 && prune.backfilled === 0,
      "prune inside the window removes nothing: "
        + JSON.stringify(prune));
    const stillSkipped = await runtime.reindexEmbeddings(options);
    check(stillSkipped.skipped_tombstoned === 1,
      "rerun inside the window skips the tombstone: "
        + JSON.stringify(stillSkipped));
    prune = await runtime.pruneTombstones({ retention_seconds: 0 });
    check(prune.pruned === 1,
      "zero-retention prune removes the tombstone: "
        + JSON.stringify(prune));
    pruneStatus = await runtime.embeddingIndexStatus();
    check(pruneStatus.tombstones === 0,
      "status tombstones back to zero: "
        + JSON.stringify(pruneStatus));
    const afterPrune = await runtime.reindexEmbeddings(options);
    check(afterPrune.reindexed === 1
      && afterPrune.skipped_tombstoned === 0,
      "rerun after prune migrates the ID again: "
        + JSON.stringify(afterPrune));
    console.log("migration status=" + JSON.stringify(status)
      + " result=" + JSON.stringify(result));
  } finally {
    await runtime.close();
  }
}

await chunkingFilterAndMinScore();
await openAiCompatibleEmbeddings();
await cancellation();
await migration();
console.log("PASS rag-delta-test");
