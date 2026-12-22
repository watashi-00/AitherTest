import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.chat.ChatResponse;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.ExtensionLoadOptions;
import io.aither.sdk.testing.FakeProvider;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

// Official metrics extension installed by aither-cli into ../extensions.
// Load before start so the extension can register its event callback.
public class MetricsTest {
    public static void main(String[] args) {
        AitherRuntime runtime = AitherRuntime.builder()
            .chatProvider(FakeProvider.chat(List.of(
                FakeProvider.respond("metrics ok"))))
            .build();
        try (runtime) {
            List<?> loaded = runtime.loadExtensions(
                ExtensionLoadOptions.builder()
                    .localDirectory(Path.of("..", "extensions"))
                    .enable("dev.aither.metrics")
                    .configure("dev.aither.metrics", "labels",
                        Map.of("service", "aithertest"))
                    .build());
            System.out.println("loaded=" + loaded);
            runtime.start();
            ChatResponse response = runtime.chat(
                List.of(ChatMessage.user("Hello metrics")));
            System.out.println("content=[" + response.message().content() + "]");
            Object config = runtime.invokeExtension("dev.aither.metrics", "config");
            System.out.println("config=" + config);
            Object rendered = runtime.invokeExtension("dev.aither.metrics", "render");
            System.out.println("render=" + rendered);
            String text = String.valueOf(rendered);
            if (!String.valueOf(config).contains("registered=true")) {
                throw new IllegalStateException("metrics extension did not register");
            }
            if (!text.contains("aither_events_total")
                    || !text.contains("aithertest")) {
                throw new IllegalStateException("render missing event series or label");
            }
            System.out.println("PASS MetricsTest");
        }
    }
}
