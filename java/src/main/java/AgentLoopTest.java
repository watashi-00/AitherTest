import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.runtime.AgentRunOptions;
import io.aither.sdk.runtime.AgentRunResult;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.AitherTool;
import io.aither.sdk.testing.FakeProvider;
import java.util.List;
import java.util.Map;

public class AgentLoopTest {
    public static void main(String[] args) {
        AitherTool weather = AitherTool.builder("get_weather")
            .description("Get the weather for a city")
            .inputSchema(Map.of(
                "type", "object",
                "properties", Map.of("city", Map.of("type", "string")),
                "required", List.of("city")))
            .timeoutMillis(5000)
            .handler(arguments -> {
                System.out.println("TOOL CALLED: " + arguments);
                return Map.of("temperature_celsius", 18);
            })
            .build();
        try (AitherRuntime runtime = AitherRuntime.builder()
                .chatProvider(FakeProvider.chat(List.of(
                    FakeProvider.toolCall("get_weather", Map.of("city", "Springfield")),
                    FakeProvider.respond("It is 18C in Springfield."))))
                .tool(weather)
                .build()
                .start()) {
            AgentRunResult result = runtime.runAgent(
                List.of(ChatMessage.user("Weather in Springfield?")),
                AgentRunOptions.builder()
                    .maxSteps(6)
                    .maxToolCalls(10)
                    .maxDurationMillis(30000)
                    .build());
            System.out.println("stopReason=" + result.stopReason());
            System.out.println("content=["
                + result.response().message().content() + "]");
            if (!"COMPLETED".equals(String.valueOf(result.stopReason()))
                    || !String.valueOf(result.response().message().content())
                        .contains("18C")) {
                throw new IllegalStateException("unexpected agent result");
            }
            System.out.println("PASS AgentLoopTest");
        }
    }
}
