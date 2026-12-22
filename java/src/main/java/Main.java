import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.chat.ChatResponse;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.AitherTool;
import java.util.List;
import java.util.Map;

// Real Ollama tool test. Model from AITHER_MODEL, default llama3.2:latest.
public class Main {
    public static void main(String[] args) {
        String model = System.getenv().getOrDefault("AITHER_MODEL", "llama3.2:latest");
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
                .chatProvider("ollama", model)
                .tool(weather)
                .timeoutSeconds(120)
                .build()
                .start()) {
            String numGpu = System.getenv("AITHER_NUM_GPU");
            ChatResponse response = runtime.chat(
                List.of(ChatMessage.user(
                    "Use the get_weather tool for Springfield and tell me the temperature.")),
                numGpu == null
                    ? io.aither.sdk.chat.ChatOptions.builder().build()
                    : io.aither.sdk.chat.ChatOptions.builder().option("num_gpu", Integer.parseInt(numGpu)).build());
            System.out.println("finish=" + response.finishReason());
            System.out.println("content=[" + response.message().content() + "]");
        }
    }
}
