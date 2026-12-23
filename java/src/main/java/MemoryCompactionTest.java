import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.runtime.Aitheron;
import io.aither.sdk.runtime.AitheronCompactionConfig;
import io.aither.sdk.runtime.AitheronConfig;
import io.aither.sdk.runtime.AitheronMemoryConfig;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.testing.FakeProvider;
import java.util.List;
import java.util.Map;

public class MemoryCompactionTest {
    public static void main(String[] args) {
        try (AitherRuntime runtime = AitherRuntime.builder()
                .chatProvider(FakeProvider.chat(List.of(
                    FakeProvider.respond("Noted."),
                    FakeProvider.respond("Still noted."))))
                .embeddingProvider(io.aither.sdk.embedding.EmbeddingProviderConfig.builder("fake").option("dimensions", 8).build())
                .vectorStore(io.aither.sdk.retrieval.VectorStoreConfig.builder("memory").build())
                .sessionStore(io.aither.sdk.runtime.SessionStoreConfig.builder("memory").build())
                .enableAitherons()
                .build()
                .start()) {
            Aitheron agent = runtime.createAitheron(AitheronConfig.builder()
                .name("support")
                .instructions("Answer briefly.")
                .sessionId("aithertest-memory-1")
                .contextBudget(2000)
                .compaction(AitheronCompactionConfig.builder()
                    .summarization(
                        AitheronCompactionConfig.Summarization.DETERMINISTIC)
                    .keepRecentTurns(2)
                    .build())
                .memory(AitheronMemoryConfig.builder()
                    .writePolicy(AitheronMemoryConfig.WritePolicy.EXPLICIT)
                    .retrieveLimit(3)
                    .build())
                .build());
            String id = agent.remember("The deploy window is Friday afternoon");
            System.out.println("remembered=" + id);
            if (id == null || id.isBlank()) {
                throw new IllegalStateException("remember returned no id");
            }
            System.out.println(agent.chat(
                ChatMessage.user("When is the deploy window?")).message().content());
            System.out.println("snapshot=" + agent.contextUsageSnapshot());
            agent.close();
            runtime.deleteAitheronSession("aithertest-memory-1");
            System.out.println("PASS MemoryCompactionTest");
        }
    }
}
