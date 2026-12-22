import io.aither.sdk.embedding.Embedding;
import io.aither.sdk.retrieval.Document;
import io.aither.sdk.retrieval.VectorSearchResult;
import io.aither.sdk.runtime.AitherRuntime;
import java.util.List;
import java.util.Map;

public class EmbeddingTest {
    public static void main(String[] args) {
        try (AitherRuntime runtime = AitherRuntime.builder()
                .embeddingProvider(io.aither.sdk.embedding.EmbeddingProviderConfig.builder("fake").option("dimensions", 8).build())
                .vectorStore(io.aither.sdk.retrieval.VectorStoreConfig.builder("memory").build())
                .build()
                .start()) {
            Embedding embedding = runtime.embed("Aither is an embeddable runtime");
            System.out.println("model=" + embedding.model()
                + " dimensions=" + embedding.dimensions());
            runtime.indexDocuments(List.of(
                new Document("intro", "Aither is an embeddable AI runtime"),
                new Document("other", "Cooking rice takes water and heat")));
            List<VectorSearchResult> matches =
                runtime.retrieve("Aither is an embeddable AI runtime", 2);
            for (VectorSearchResult match : matches) {
                System.out.println("match=" + match.document().id()
                    + " score=" + match.score());
            }
            if (matches.isEmpty() || !"intro".equals(matches.get(0).document().id())) {
                throw new IllegalStateException("relevant document not first");
            }
            System.out.println("PASS EmbeddingTest");
        }
    }
}
