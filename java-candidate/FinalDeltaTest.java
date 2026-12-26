import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.chat.ContentPart;
import io.aither.sdk.runtime.AgentRunOptions;
import io.aither.sdk.runtime.AgentRunResult;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.AitherTool;
import io.aither.sdk.chat.ChatProviderConfig;
import io.aither.sdk.testing.FakeProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Candidate-only consumer test for the final 0.9.0 delta after the
// RAG rounds: chat/provider contracts (#359), runtime guards (#360),
// and provider connection errors (#355). Run against a local
// candidate build, not the published packages. The typed metrics
// load in MetricsTest covers the processor and loader contract
// (#361) on the same candidate.
public class FinalDeltaTest {
    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException("FinalDeltaTest: " + message);
        }
    }

    public static void main(String[] args) {
        // Agent policy keys inside chatOptions reject (#360).
        boolean collisionRejected = false;
        try {
            AgentRunOptions.builder().chatOptions(Map.of("max_steps", 99));
        } catch (IllegalArgumentException error) {
            collisionRejected = error.getMessage().contains("agent run option");
        }
        check(collisionRejected, "chatOptions agent key must reject");

        AitherTool weather = AitherTool.builder("get_weather")
            .description("Get the weather for a city")
            .inputSchema(Map.of(
                "type", "object",
                "properties", Map.of("city", Map.of("type", "string")),
                "required", List.of("city")))
            .timeoutMillis(5000)
            .handler(arguments -> Map.of("temperature_celsius", 18))
            .build();
        List<String> events = new ArrayList<>();
        try (AitherRuntime runtime = AitherRuntime.builder()
                .chatProvider(FakeProvider.chat(List.of(
                    FakeProvider.toolCall("get_weather", Map.of("city", "Springfield")),
                    FakeProvider.respond("It is 18C in Springfield."))))
                .tool(weather)
                .build()
                .start()) {
            // Audio parts outside wav/mp3 fail central validation (#359).
            boolean audioRejected = false;
            try {
                runtime.chat(List.of(ChatMessage.userParts(List.of(
                    ContentPart.text("listen"),
                    ContentPart.audioData("audio/ogg", "AAAA")))));
            } catch (RuntimeException error) {
                audioRejected = String.valueOf(error.getMessage())
                    .contains("invalid_content")
                    || String.valueOf(error.getMessage()).contains("audio");
            }
            check(audioRejected, "audio/ogg part must reject");

            // Throwing onEvent observer is isolated and step_started
            // is delivered first (#360).
            AgentRunResult result = runtime.runAgent(
                List.of(ChatMessage.user("Weather in Springfield?")),
                AgentRunOptions.builder()
                    .maxSteps(6)
                    .onEvent(event -> {
                        events.add(String.valueOf(event.type()));
                        throw new IllegalStateException("observer boom");
                    })
                    .build());
            check("COMPLETED".equals(String.valueOf(result.stopReason())),
                "throwing observer must not fail the run, got "
                    + result.stopReason());
            check(String.valueOf(result.response().message().content())
                    .contains("18C"),
                "agent result content mismatch");
            check(!events.isEmpty() && "STEP_STARTED".equals(events.get(0)),
                "first observer event must be STEP_STARTED, got " + events);
        }

        // Provider connection failure names the host and the next
        // step (#355). Port 1 on loopback refuses immediately.
        try (AitherRuntime offline = AitherRuntime.builder()
                .chatProvider(ChatProviderConfig.builder("ollama")
                    .model("llama3.2:1b")
                    .option("base_url", "http://127.0.0.1:1")
                    .build())
                .build()
                .start()) {
            boolean named = false;
            try {
                offline.chat(List.of(ChatMessage.user("hi")));
            } catch (RuntimeException error) {
                String message = String.valueOf(error.getMessage());
                named = message.contains("127.0.0.1:1")
                    && message.contains("Check that the provider is running");
                if (!named) {
                    System.out.println("connection error was: " + message);
                }
            }
            check(named, "connection failure must name host and next step");
        }
        System.out.println("PASS FinalDeltaTest");
    }
}
