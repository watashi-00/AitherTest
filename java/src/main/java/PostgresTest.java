import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.retrieval.Document;
import io.aither.sdk.retrieval.VectorSearchResult;
import io.aither.sdk.runtime.Aitheron;
import io.aither.sdk.runtime.AitheronConfig;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.testing.FakeProvider;
import java.util.List;
import java.util.Map;

// Needs a disposable PostgreSQL with pgvector and AITHER_PG_* in the
// environment. Opt-in with AITHERTEST_POSTGRES=1 so it never writes to
// a database by accident.
public class PostgresTest {
    public static void main(String[] args) {
        if (!"1".equals(System.getenv("AITHERTEST_POSTGRES"))) {
            System.out.println("SKIP PostgresTest: set AITHERTEST_POSTGRES=1 "
                + "with a disposable PostgreSQL and AITHER_PG_* set");
            return;
        }
        Map<String, Object> pg = Map.of(
            "host", env("AITHER_PG_HOST", "127.0.0.1"),
            "port", Integer.parseInt(env("AITHER_PG_PORT", "5432")),
            "database", env("AITHER_PG_DATABASE", "aither"),
            "user", env("AITHER_PG_USER", "aither"),
            "password", env("AITHER_PG_PASSWORD", ""),
            "dimensions", 8);
        try (AitherRuntime runtime = AitherRuntime.builder()
                .chatProvider(FakeProvider.chat(List.of(
                    FakeProvider.respond("Stored in PostgreSQL."))))
                .embeddingProvider(io.aither.sdk.embedding.EmbeddingProviderConfig.builder("fake").option("dimensions", 8).build())
                .vectorStore(io.aither.sdk.retrieval.VectorStoreConfig.builder("postgres").options(pg).build())
                .sessionStore(io.aither.sdk.runtime.SessionStoreConfig.builder("postgres").options(pg).build())
                .enableAitherons()
                .build()
                .start()) {
            runtime.indexDocuments(List.of(
                new Document("pg-intro", "Aither runs on PostgreSQL")));
            List<VectorSearchResult> matches =
                runtime.retrieve("Aither runs on PostgreSQL", 1);
            System.out.println("match=" + matches.get(0).document().id());
            if (!"pg-intro".equals(matches.get(0).document().id())) {
                throw new IllegalStateException("unexpected match");
            }
            Aitheron agent = runtime.createAitheron(AitheronConfig.builder()
                .name("pg")
                .sessionId("aithertest-pg-1")
                .build());
            System.out.println(agent.chat(
                ChatMessage.user("Hello")).message().content());
            agent.close();
            System.out.println("PASS PostgresTest");
        }
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
