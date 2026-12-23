// Real multimodal test against a vision model in Ollama, model from
// AITHER_VISION_MODEL, default moondream:latest. Run from java/ so
// assets/scene.png resolves.
import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.chat.ContentPart;
import io.aither.sdk.runtime.AitherRuntime;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

public class MultimodalTest {
    public static void main(String[] args) throws Exception {
        String model = System.getenv().getOrDefault("AITHER_VISION_MODEL", "moondream:latest");
        byte[] image = Files.readAllBytes(Path.of("assets/scene.png"));
        String data = Base64.getEncoder().encodeToString(image);
        try (AitherRuntime runtime = AitherRuntime.builder()
                .chatProvider("ollama", model)
                .timeoutSeconds(180)
                .build()
                .start()) {
            var response = runtime.chat(List.of(ChatMessage.userParts(List.of(
                ContentPart.text("Describe this image in one sentence."),
                ContentPart.imageData("image/png", data)))));
            System.out.println("content=[" + response.message().content() + "]");
        }
    }
}
