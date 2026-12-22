import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.chat.ChatResponse;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.AitherTool;
import io.aither.sdk.testing.FakeProvider;
import java.util.List;
import java.util.Map;

public class FakeTest {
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
            ChatResponse response = runtime.chat(
                List.of(ChatMessage.user("Weather in Springfield?")));
            System.out.println("finish=" + response.finishReason());
            System.out.println("content=[" + response.message().content() + "]");
            if (!String.valueOf(response.message().content()).contains("18C")) {
                throw new IllegalStateException("unexpected content");
            }
            System.out.println("PASS FakeTest");
        }
    }
}
