import com.sun.net.httpserver.HttpServer;
import io.aither.sdk.embedding.Embedding;
import io.aither.sdk.embedding.EmbeddingProviderConfig;
import io.aither.sdk.retrieval.ChunkingOptions;
import io.aither.sdk.retrieval.Document;
import io.aither.sdk.retrieval.EmbeddingIndexStatus;
import io.aither.sdk.retrieval.EmbeddingMigrationOptions;
import io.aither.sdk.retrieval.IndexDocumentsOptions;
import io.aither.sdk.retrieval.PruneTombstonesOptions;
import io.aither.sdk.retrieval.PruneTombstonesResult;
import io.aither.sdk.retrieval.ReindexEmbeddingsResult;
import io.aither.sdk.retrieval.RetrieveOptions;
import io.aither.sdk.retrieval.VectorSearchResult;
import io.aither.sdk.retrieval.VectorStoreConfig;
import io.aither.sdk.runtime.AitherRuntime;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Candidate-only consumer test for the RAG delta after 0.8.0: typed
// Java chunking and metadata filter, inclusive minScore, embeddings
// through openai_compatible against a local server, embedding
// migration and reindex, and cancellation by closing the Runtime.
// The migration section needs the disposable PostgreSQL opt-in
// (AITHERTEST_POSTGRES=1 with AITHER_PG_* set), like PostgresTest.
public class RagDeltaTest {
    public static void main(String[] args) throws Exception {
        chunkingFilterAndMinScore();
        openAiCompatibleEmbeddings();
        cancellationByClose();
        migration();
        System.out.println("PASS RagDeltaTest");
    }

    private static void chunkingFilterAndMinScore() {
        try (AitherRuntime runtime = AitherRuntime.builder()
                .embeddingProvider(EmbeddingProviderConfig.builder("fake")
                    .option("dimensions", 8).build())
                .vectorStore(VectorStoreConfig.builder("memory").build())
                .build()
                .start()) {
            String longText = "alpha bravo charlie delta echo foxtrot golf "
                + "hotel india juliet kilo lima mike november oscar papa";
            int indexed = runtime.indexDocuments(List.of(
                    new Document("doc-a", longText, Map.of("tenant", "a")),
                    new Document("doc-b", longText, Map.of("tenant", "b"))),
                IndexDocumentsOptions.builder()
                    .chunking(ChunkingOptions.of(40, 8))
                    .embeddingBatchSize(2)
                    .build());
            check(indexed > 2, "chunked indexing returns the chunk count");
            List<VectorSearchResult> filtered = runtime.retrieve(
                "alpha bravo", RetrieveOptions.builder()
                    .limit(50).filter("tenant", "a").build());
            check(!filtered.isEmpty(), "filter returns matches");
            for (VectorSearchResult match : filtered) {
                check("a".equals(match.document().metadata().get("tenant")),
                    "filter keeps only tenant a");
                check(match.document().id().startsWith("doc-a#chunk-"),
                    "chunk ids carry the source id: " + match.document().id());
                check("doc-a".equals(
                        match.document().metadata().get("aither_source_id")),
                    "chunk metadata carries aither_source_id");
            }
            // Inclusive threshold: minScore equal to a returned score
            // keeps that result, above the top score keeps nothing.
            double boundary = filtered.get(filtered.size() - 1).score();
            List<VectorSearchResult> thresholded = runtime.retrieve(
                "alpha bravo", RetrieveOptions.builder()
                    .limit(50).filter("tenant", "a").minScore(boundary)
                    .build());
            check(thresholded.size() == filtered.size(),
                "minScore is inclusive at the boundary score");
            double globalTop = runtime.retrieve("alpha bravo", 50)
                .get(0).score();
            check(runtime.retrieve("alpha bravo", RetrieveOptions.builder()
                    .limit(50).minScore(globalTop + 0.5).build())
                .isEmpty(), "minScore above every score returns nothing");
            // Reindexing a shorter document removes its stale chunks.
            int reindexed = runtime.indexDocuments(List.of(
                    new Document("doc-a", "alpha", Map.of("tenant", "a"))),
                IndexDocumentsOptions.builder()
                    .chunking(ChunkingOptions.of(40, 8)).build());
            check(reindexed == 1, "short document indexes as one chunk");
            List<VectorSearchResult> after = runtime.retrieve(
                "alpha", RetrieveOptions.builder()
                    .limit(50).filter("tenant", "a").build());
            check(after.size() == 1,
                "stale chunks are removed on reindex, got " + after.size());
            // Validation parity: empty filter and bad keys fail locally.
            expectIllegalArgument(() -> RetrieveOptions.of(1, Map.of()));
            expectIllegalArgument(() -> RetrieveOptions.builder()
                .limit(1).filter("bad key!", "a").build());
            expectIllegalArgument(() -> ChunkingOptions.of(10, 10));
            System.out.println("chunking/filter/minScore indexed=" + indexed
                + " filtered=" + filtered.size());
        }
    }

    private static void openAiCompatibleEmbeddings() throws Exception {
        try (LocalEmbeddingServer server = new LocalEmbeddingServer(0)) {
            try (AitherRuntime runtime = AitherRuntime.builder()
                    .embeddingProvider(EmbeddingProviderConfig
                        .builder("openai_compatible")
                        .model("local-embed")
                        .option("base_url", server.baseUrl())
                        .build())
                    .vectorStore(VectorStoreConfig.builder("memory").build())
                    .build()
                    .start()) {
                Embedding embedding = runtime.embed("alpha alpha alpha");
                // The server omits the response model and per-item
                // index; the configured model is the fallback.
                check("local-embed".equals(embedding.model()),
                    "model falls back to the configured model");
                check(embedding.dimensions() == 4, "four dimensions");
                runtime.indexDocuments(List.of(
                    new Document("alpha-doc", "alpha alpha alpha"),
                    new Document("beta-doc", "beta beta")));
                List<VectorSearchResult> matches =
                    runtime.retrieve("alpha alpha alpha", 2);
                check("alpha-doc".equals(matches.get(0).document().id()),
                    "compatible embeddings rank the matching document first");
                System.out.println("openai_compatible embed+retrieve ok, "
                    + "requests=" + server.requests());
            }
            // A configured dimension the server does not honor fails
            // explicitly instead of indexing a different space.
            try (AitherRuntime runtime = AitherRuntime.builder()
                    .embeddingProvider(EmbeddingProviderConfig
                        .builder("openai_compatible")
                        .model("local-embed")
                        .option("base_url", server.baseUrl())
                        .option("dimensions", 99)
                        .build())
                    .vectorStore(VectorStoreConfig.builder("memory").build())
                    .build()
                    .start()) {
                boolean failed = false;
                try {
                    runtime.embed("alpha");
                } catch (RuntimeException error) {
                    failed = true;
                    System.out.println("dimensions mismatch error: "
                        + firstLine(error.getMessage()));
                }
                check(failed, "dimension mismatch fails explicitly");
            }
        }
    }

    private static void cancellationByClose() throws Exception {
        try (LocalEmbeddingServer server = new LocalEmbeddingServer(5000)) {
            AitherRuntime runtime = AitherRuntime.builder()
                .embeddingProvider(EmbeddingProviderConfig
                    .builder("openai_compatible")
                    .model("local-embed")
                    .option("base_url", server.baseUrl())
                    .build())
                .vectorStore(VectorStoreConfig.builder("memory").build())
                .build()
                .start();
            AtomicReference<Throwable> failure = new AtomicReference<>();
            Thread caller = new Thread(() -> {
                try {
                    runtime.embed("slow");
                } catch (Throwable error) {
                    failure.set(error);
                }
            });
            long started = System.nanoTime();
            caller.start();
            Thread.sleep(400);
            runtime.close();
            caller.join(10000);
            long elapsedMillis = (System.nanoTime() - started) / 1_000_000;
            check(!caller.isAlive(), "cancelled call returns");
            check(failure.get() != null,
                "closing the Runtime cancels the in-flight embed");
            check(elapsedMillis < 4000,
                "cancellation interrupts instead of waiting out the "
                    + "server delay, elapsed=" + elapsedMillis + "ms");
            System.out.println("cancellation by close elapsed="
                + elapsedMillis + "ms error="
                + firstLine(String.valueOf(failure.get().getMessage())));
        }
    }

    private static void migration() {
        if (!"1".equals(System.getenv("AITHERTEST_POSTGRES"))) {
            System.out.println("SKIP RagDeltaTest migration: set "
                + "AITHERTEST_POSTGRES=1 with a disposable PostgreSQL "
                + "and AITHER_PG_* set");
            return;
        }
        String suffix = Long.toString(System.currentTimeMillis(), 36);
        VectorStoreConfig oldStore =
            pgStore("rag_delta_java_old_" + suffix, 8);
        VectorStoreConfig newStore =
            pgStore("rag_delta_java_new_" + suffix, 16);
        try (AitherRuntime runtime = AitherRuntime.builder()
                .embeddingProvider(EmbeddingProviderConfig.builder("fake")
                    .option("model", "rag-old")
                    .option("dimensions", 8).build())
                .vectorStore(oldStore)
                .build()
                .start()) {
            runtime.indexDocuments(List.of(
                new Document("mig-a", "alpha document",
                    Map.of("tenant", "a")),
                new Document("mig-b", "beta document",
                    Map.of("tenant", "b"))));
        }
        try (AitherRuntime runtime = AitherRuntime.builder()
                .embeddingProvider(EmbeddingProviderConfig.builder("fake")
                    .option("model", "rag-new")
                    .option("dimensions", 16).build())
                .vectorStore(newStore)
                .build()
                .start()) {
            EmbeddingMigrationOptions statusOptions =
                EmbeddingMigrationOptions.builder()
                    .source(oldStore)
                    .batchSize(1)
                    .expectedEmbedding("rag-new", 16)
                    .build();
            EmbeddingMigrationOptions options =
                EmbeddingMigrationOptions.builder()
                    .source(oldStore)
                    .batchSize(1)
                    .expectedEmbedding("rag-new", 16)
                    .deleteStale(false)
                    .build();
            EmbeddingIndexStatus status =
                runtime.embeddingIndexStatus(statusOptions);
            check(status.total() == 2 && status.stale() == 2
                    && status.matching() == 0,
                "status reports the old entries as stale: " + status);
            check(status.staleModels().size() == 1
                    && "rag-old".equals(status.staleModels().get(0).model())
                    && status.staleModels().get(0).count() == 2,
                "stale entries group by old model");
            // Deleting mig-b in the target before migration records
            // a tombstone: the rerun must skip it instead of
            // resurrecting it from the source store.
            runtime.deleteDocuments(List.of("mig-b"));
            ReindexEmbeddingsResult result =
                runtime.reindexEmbeddings(options);
            check(result.scanned() == 2 && result.reindexed() == 1
                    && result.skippedTombstoned() == 1,
                "reindex migrates mig-a and skips tombstoned mig-b: "
                    + result);
            List<VectorSearchResult> deleted = runtime.retrieve(
                "beta document", RetrieveOptions.builder()
                    .limit(2).filter("tenant", "b").build());
            check(deleted.isEmpty(),
                "tombstoned document stays deleted after migration");
            List<VectorSearchResult> matches = runtime.retrieve(
                "alpha document", RetrieveOptions.builder()
                    .limit(2).filter("tenant", "a").build());
            check(matches.size() == 1
                    && "mig-a".equals(matches.get(0).document().id()),
                "migrated entries are searchable with their metadata");
            ReindexEmbeddingsResult again =
                runtime.reindexEmbeddings(
                    EmbeddingMigrationOptions.defaults());
            check(again.reindexed() == 0 && again.skippedMatching() == 1,
                "in-place rerun is a no-op: " + again);
            // An explicit index clears the tombstone.
            runtime.indexDocuments(List.of(
                new Document("mig-b", "beta document",
                    Map.of("tenant", "b"))));
            List<VectorSearchResult> restored = runtime.retrieve(
                "beta document", RetrieveOptions.builder()
                    .limit(2).filter("tenant", "b").build());
            check(restored.size() == 1
                    && "mig-b".equals(restored.get(0).document().id()),
                "explicit index clears the tombstone");
            // Prune inside the retention window removes nothing and
            // the rerun still skips the tombstone; a zero-retention
            // operator prune removes it and the next rerun migrates
            // the ID again.
            runtime.deleteDocuments(List.of("mig-b"));
            EmbeddingIndexStatus pruneStatus =
                runtime.embeddingIndexStatus();
            check(pruneStatus.tombstones() == 1,
                "status counts the tombstone: " + pruneStatus);
            PruneTombstonesResult prune = runtime.pruneTombstones(
                PruneTombstonesOptions.builder()
                    .retentionSeconds(100000000.0).build());
            check(prune.pruned() == 0 && prune.backfilled() == 0,
                "prune inside the window removes nothing: " + prune);
            ReindexEmbeddingsResult stillSkipped =
                runtime.reindexEmbeddings(options);
            check(stillSkipped.skippedTombstoned() == 1,
                "rerun inside the window skips the tombstone: "
                    + stillSkipped);
            prune = runtime.pruneTombstones(
                PruneTombstonesOptions.builder()
                    .retentionSeconds(0.0).build());
            check(prune.pruned() == 1,
                "zero-retention prune removes the tombstone: " + prune);
            check(runtime.embeddingIndexStatus().tombstones() == 0,
                "status tombstones back to zero");
            ReindexEmbeddingsResult afterPrune =
                runtime.reindexEmbeddings(options);
            check(afterPrune.reindexed() == 1
                    && afterPrune.skippedTombstoned() == 0,
                "rerun after prune migrates the ID again: " + afterPrune);
            System.out.println("migration status=" + status
                + " result=" + result);
        }
    }

    private static VectorStoreConfig pgStore(String table, int dimensions) {
        return VectorStoreConfig.builder("postgres")
            .options(Map.of(
                "host", env("AITHER_PG_HOST", "127.0.0.1"),
                "port", Integer.parseInt(env("AITHER_PG_PORT", "5432")),
                "database", env("AITHER_PG_DATABASE", "aither"),
                "user", env("AITHER_PG_USER", "aither"),
                "password", env("AITHER_PG_PASSWORD", ""),
                "table_name", table,
                "dimensions", dimensions))
            .build();
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException("RagDeltaTest: " + message);
        }
    }

    private static void expectIllegalArgument(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new IllegalStateException(
            "RagDeltaTest: expected IllegalArgumentException");
    }

    private static String firstLine(String text) {
        int newline = text.indexOf('\n');
        return newline < 0 ? text : text.substring(0, newline);
    }

    // Minimal OpenAI-compatible embedding server: GET /v1/models and
    // POST /v1/embeddings with a tolerant envelope (no response model,
    // no per-item index), vectors derived from word counts.
    private static final class LocalEmbeddingServer
            implements AutoCloseable {
        private final HttpServer server;
        private final int delayMillis;
        private int requests;

        LocalEmbeddingServer(int delayMillis) throws IOException {
            this.delayMillis = delayMillis;
            server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/v1/models", exchange -> {
                respond(exchange, "{\"data\":[{\"id\":\"local-embed\"}]}");
            });
            server.createContext("/v1/embeddings", exchange -> {
                requests++;
                String body = new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
                if (delayMillis > 0) {
                    try {
                        Thread.sleep(delayMillis);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                    }
                }
                StringBuilder data = new StringBuilder();
                Matcher inputs = Pattern.compile("\"([^\"]*)\"")
                    .matcher(extractInputArray(body));
                boolean first = true;
                while (inputs.find()) {
                    if (!first) {
                        data.append(',');
                    }
                    first = false;
                    data.append("{\"embedding\":")
                        .append(vectorJson(inputs.group(1))).append('}');
                }
                respond(exchange, "{\"data\":[" + data + "]}");
            });
            server.start();
        }

        String baseUrl() {
            return "http://127.0.0.1:" + server.getAddress().getPort()
                + "/v1";
        }

        int requests() {
            return requests;
        }

        @Override
        public void close() {
            server.stop(0);
        }

        private static String extractInputArray(String body) {
            int start = body.indexOf("\"input\"");
            int open = body.indexOf('[', start);
            int close = body.lastIndexOf(']');
            if (open >= 0 && close > open) {
                return body.substring(open, close + 1);
            }
            int colon = body.indexOf(':', start);
            return body.substring(colon + 1, body.lastIndexOf('}'));
        }

        private static String vectorJson(String text) {
            double alpha = count(text, "alpha");
            double beta = count(text, "beta");
            double length = Math.max(1, text.length());
            double norm = Math.sqrt(alpha * alpha + beta * beta + 1);
            return "[" + (alpha / norm) + "," + (beta / norm) + ","
                + (1 / norm) + "," + (length / (length + 10)) + "]";
        }

        private static int count(String text, String word) {
            int total = 0;
            int index = 0;
            while ((index = text.indexOf(word, index)) >= 0) {
                total++;
                index += word.length();
            }
            return total;
        }

        private static void respond(
                com.sun.net.httpserver.HttpExchange exchange, String body)
                throws IOException {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders()
                .set("Content-Type", "application/json");
            try {
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(bytes);
                }
            } catch (IOException disconnected) {
                // The cancellation section disconnects on purpose.
            }
        }
    }
}
