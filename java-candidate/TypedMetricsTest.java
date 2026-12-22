import generated.metrics.MetricsExtension;
import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.chat.ChatResponse;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.ExtensionArguments;
import io.aither.sdk.runtime.ExtensionLoadOptions;
import io.aither.sdk.testing.FakeProvider;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

// Typed calls into the official metrics extension 0.2.0 installed in
// ../extensions. The interface in generated/metrics was produced by
// GenerateTypedExtensions from the declaration captured at load time;
// every call below goes through runtime.extensionInterface with the
// generated records. Load before start so the extension can register
// its event callback. Needs a candidate SDK with typed extension
// functions, so this lives in java-candidate, outside the Maven build
// that compiles against the published SDK.
public class TypedMetricsTest {
    public static void main(String[] args) {
        AitherRuntime runtime = AitherRuntime.builder()
            .chatProvider(FakeProvider.chat(List.of(
                FakeProvider.respond("typed metrics ok"))))
            .build();
        try (runtime) {
            runtime.loadExtensions(
                ExtensionLoadOptions.builder()
                    .localDirectory(Path.of("..", "extensions"))
                    .enable("dev.aither.metrics")
                    .build());
            runtime.start();
            ChatResponse response = runtime.chat(
                List.of(ChatMessage.user("Hello typed metrics")));
            System.out.println("content=["
                + response.message().content() + "]");

            MetricsExtension metrics = runtime.extensionInterface(
                "dev.aither.metrics", MetricsExtension.class);

            MetricsExtension.ConfigResult config = metrics.config();
            System.out.println("config endpoint=" + config.endpoint()
                + " port=" + config.port()
                + " recordedEvents=" + config.recordedEvents()
                + " registered=" + config.registered()
                + " enabled=" + config.enabled()
                + " collectors=" + config.collectors()
                + " labels=" + config.labels());
            if (!config.registered()) {
                throw new IllegalStateException(
                    "metrics extension did not register");
            }
            if (config.port() < 1 || config.port() > 65535) {
                throw new IllegalStateException(
                    "config port outside declared bounds: " + config.port());
            }

            MetricsExtension.RecordResult recorded = metrics.record(
                new MetricsExtension.RecordParams(
                    new MetricsExtension.RecordParamsEvent(
                        new MetricsExtension.RecordParamsEventCost(
                            0.01, "USD"),
                        12.5,
                        "fake-model",
                        "chat",
                        "success",
                        "fake",
                        null,
                        "chat",
                        new MetricsExtension.RecordParamsEventUsage(
                            3L, 5L, 8L))));
            System.out.println("record recorded=" + recorded.recorded()
                + " reason=" + recorded.reason());
            if (!recorded.recorded()) {
                throw new IllegalStateException(
                    "manual record was not recorded: " + recorded.reason());
            }

            MetricsExtension.SnapshotResult snapshot = metrics.snapshot(
                new MetricsExtension.SnapshotParams(null));
            System.out.println("snapshot registered="
                + snapshot.registered()
                + " recordedEvents=" + snapshot.recordedEvents()
                + " seriesCount=" + snapshot.seriesCount()
                + " events=" + snapshot.events().size()
                + " tokens=" + snapshot.tokens().size()
                + " cost=" + snapshot.cost().size()
                + " duration=" + snapshot.duration().size());
            if (!snapshot.registered() || snapshot.recordedEvents() < 1) {
                throw new IllegalStateException(
                    "snapshot missing registered events");
            }

            MetricsExtension.RenderResult rendered = metrics.render(
                new MetricsExtension.RenderParams(null));
            System.out.println("render contentType="
                + rendered.contentType()
                + " endpoint=" + rendered.endpoint()
                + " registered=" + rendered.registered());
            System.out.println(rendered.body());
            if (!rendered.body().contains("aither_events_total")) {
                throw new IllegalStateException(
                    "render missing event series");
            }
            // Fractional value in an integer field, sent through the
            // dynamic path because the typed handle will not compile it:
            // the error must name the function and the field.
            String fractionalError = expectFailure(() ->
                runtime.invokeExtension(
                    "dev.aither.metrics", "record",
                    ExtensionArguments.builder()
                        .put("event", Map.of(
                            "type", "chat",
                            "usage", Map.of("prompt_tokens", 1.5)))
                        .build()));
            System.out.println("fractional error: " + fractionalError);
            if (!fractionalError.contains("record")
                    || !fractionalError.contains("prompt_tokens")) {
                throw new IllegalStateException(
                    "fractional error does not name function and field: "
                        + fractionalError);
            }
            System.out.println("PASS TypedMetricsTest");
        }
    }

    private static String expectFailure(Runnable call) {
        try {
            call.run();
        } catch (RuntimeException failure) {
            StringBuilder messages = new StringBuilder();
            for (Throwable current = failure;
                    current != null;
                    current = current.getCause()) {
                if (messages.length() > 0) {
                    messages.append(" <- ");
                }
                messages.append(current.getMessage());
            }
            return messages.toString();
        }
        throw new IllegalStateException("expected the call to fail");
    }
}
