import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.embedding.EmbeddingProviderConfig;
import io.aither.sdk.retrieval.Document;
import io.aither.sdk.retrieval.VectorStoreConfig;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.PersistenceRetryResult;
import io.aither.sdk.runtime.PersistenceStatus;
import io.aither.sdk.runtime.SessionStoreConfig;
import io.aither.sdk.testing.FakeProvider;
import java.util.List;
import java.util.Map;

// Typed persistence status and retry results against a real persistent
// store. Needs a disposable PostgreSQL with pgvector and AITHER_PG_* in
// the environment. Opt-in with AITHERTEST_POSTGRES=1. Lives in
// java-candidate because PersistenceRetryResult and
// PersistenceStatus.lastError landed after the published 0.8.0 SDK.
public class PersistenceTypedTest {
    public static void main(String[] args) {
        if (!"1".equals(System.getenv("AITHERTEST_POSTGRES"))) {
            System.out.println("SKIP PersistenceTypedTest: set "
                + "AITHERTEST_POSTGRES=1 with a disposable PostgreSQL "
                + "and AITHER_PG_* set");
            return;
        }
        // Persistence status and retry only report stores wrapped in
        // the outbox write policy; a direct store has no pending state.
        Map<String, Object> vectorPg = pg("vector");
        Map<String, Object> sessionPg = pg("session");
        try (AitherRuntime runtime = AitherRuntime.builder()
                .chatProvider(FakeProvider.chat(List.of(
                    FakeProvider.respond("Stored."))))
                .embeddingProvider(EmbeddingProviderConfig.builder("fake")
                    .option("dimensions", 8).build())
                .vectorStore(VectorStoreConfig.builder("postgres")
                    .options(vectorPg).build())
                .sessionStore(SessionStoreConfig.builder("postgres")
                    .options(sessionPg).build())
                .enableAitherons()
                .build()
                .start()) {
            runtime.indexDocuments(List.of(
                new Document("persistence-typed", "typed persistence")));
            Map<String, PersistenceStatus> statuses =
                runtime.persistenceStatus();
            System.out.println("statuses=" + statuses);
            if (statuses.isEmpty()) {
                throw new IllegalStateException(
                    "persistenceStatus returned no stores");
            }
            for (PersistenceStatus status : statuses.values()) {
                if (status.pending() < 0 || status.failed() < 0
                        || status.bytes() < 0) {
                    throw new IllegalStateException(
                        "negative persistence status: " + status);
                }
                // lastError is part of the typed record since 0.9.0.
                System.out.println("lastError=" + status.lastError());
            }
            Map<String, PersistenceRetryResult> retry =
                runtime.retryPersistence();
            System.out.println("retry=" + retry);
            Map<String, PersistenceRetryResult> forced =
                runtime.retryPersistence(true);
            System.out.println("retryForced=" + forced);
            for (PersistenceRetryResult result : forced.values()) {
                if (result.attempted() < 0 || result.delivered() < 0
                        || result.remaining() < 0
                        || result.delivered() > result.attempted()) {
                    throw new IllegalStateException(
                        "inconsistent retry result: " + result);
                }
            }
            System.out.println("PASS PersistenceTypedTest");
        }
    }

    private static Map<String, Object> pg(String name) {
        return Map.of(
            "host", env("AITHER_PG_HOST", "127.0.0.1"),
            "port", Integer.parseInt(env("AITHER_PG_PORT", "5432")),
            "database", env("AITHER_PG_DATABASE", "aither"),
            "user", env("AITHER_PG_USER", "aither"),
            "password", env("AITHER_PG_PASSWORD", ""),
            "dimensions", 8,
            "write_policy", "outbox",
            "outbox", Map.of("path",
                "/tmp/aithertest-persistence-" + name + "-outbox.json"));
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
