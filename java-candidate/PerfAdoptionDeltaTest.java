import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.chat.ChatResponse;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.testing.FakeProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

// Candidate-only consumer test for the performance and adoption delta
// (#373, #374): sustained turn replacement must not fail with
// transport QUEUE_FULL, and transported arrays (usage snapshot) must
// stay lists. Run against a local candidate build, not the published
// packages. The pool headroom and shared array metatable themselves
// are gated deterministically by
// tests/runtime/lua/runtime/perf_budget_test.lua in the Aither tree.
public class PerfAdoptionDeltaTest {
    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException("PerfAdoptionDeltaTest: " + message);
        }
    }

    public static void main(String[] args) throws Exception {
        List<Map<String, Object>> script = new ArrayList<>();
        for (int i = 0; i < 80; i++) {
            script.add(FakeProvider.respond("delta ok"));
        }
        try (AitherRuntime runtime = AitherRuntime.builder()
                .chatProvider(FakeProvider.chat(script))
                .build()
                .start()) {
            for (int i = 0; i < 30; i++) {
                ChatResponse response = runtime.chat(
                    List.of(ChatMessage.user("turn " + i)));
                check("delta ok".equals(response.message().content()),
                    "sequential turn " + i);
            }
            try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
                List<Future<ChatResponse>> futures = new ArrayList<>();
                for (int i = 0; i < 20; i++) {
                    int turn = i;
                    futures.add(pool.submit(() -> runtime.chat(
                        List.of(ChatMessage.user("parallel " + turn)))));
                }
                for (Future<ChatResponse> future : futures) {
                    check("delta ok".equals(future.get().message().content()),
                        "parallel turn");
                }
            }
            Map<String, Object> snapshot = runtime.usageSnapshot();
            check(snapshot.get("by_provider_model") instanceof List,
                "usage snapshot by_provider_model is a list");
            check(snapshot.get("by_aitheron") instanceof List,
                "usage snapshot by_aitheron is a list");
            System.out.println("PASS PerfAdoptionDeltaTest");
        }
    }
}
