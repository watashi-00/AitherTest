import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.chat.ChatResponse;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.AitherExtensions;
import io.aither.sdk.runtime.ExtensionArguments;
import io.aither.sdk.testing.FakeProvider;
import java.util.List;
import java.util.Map;

// Main metrics test: typed calls into the official metrics extension
// installed in ../extensions. The extension is declared with
// @AitherExtensions below: the annotation processor shipped in the
// SDK generates MetricsExtension from its declaration during this
// compilation, and loadExtension returns the typed handle ready.
// Nothing is generated or compiled after the load. The snapshot series
// entries stay open tables, List<Map<String, Object>>, because their
// label names are dynamic, as the declaration states. Load before
// start so the extension can register its event callback. This lives
// in java-candidate while the typed loadExtension flow is validated
// against a candidate SDK and plugin, and moves to
// java/src/main/java/MetricsTest.java once a release publishes it.
@AitherExtensions("../extensions/metrics")
public class MetricsTest {
    public static void main(String[] args) {
        AitherRuntime runtime = AitherRuntime.builder()
            .chatProvider(FakeProvider.chat(List.of(
                FakeProvider.respond("metrics ok"))))
            .build();
        try (runtime) {
            // Single declaration: the annotation above names the
            // extension directory, the generated interface embeds its
            // manifest path, and this load repeats no path. The
            // explicit loadExtension(String, Map, Class) form remains
            // equally valid.
            MetricsExtension metrics = runtime.loadExtension(
                Map.of("labels", Map.of("service", "aithertest")),
                MetricsExtension.class);
            runtime.start();
            ChatResponse response = runtime.chat(
                List.of(ChatMessage.user("Hello metrics")));
            System.out.println("content=["
                + response.message().content() + "]");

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
            if (!"aithertest".equals(config.labels().get("service"))) {
                throw new IllegalStateException(
                    "config labels missing service=aithertest: "
                        + config.labels());
            }
            if (config.port() < 1 || config.port() > 65535) {
                throw new IllegalStateException(
                    "config port outside declared bounds: " + config.port());
            }

            MetricsExtension.RecordResult recorded = metrics.record(
                new MetricsExtension.RecordParams(
                    new MetricsExtension.Event(
                        new MetricsExtension.Cost(
                            0.01, "USD"),
                        12.5,
                        "fake-model",
                        "chat",
                        "success",
                        "fake",
                        null,
                        "chat",
                        new MetricsExtension.Usage(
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
            if (!rendered.body().contains("aither_events_total")
                    || !rendered.body().contains("aithertest")) {
                throw new IllegalStateException(
                    "render missing event series or label");
            }
            // Declared functions only run through the typed handle. The
            // undeclared escape hatch rejects record before argument
            // validation, even with an argument the declaration would
            // refuse, and names the declared function and
            // extensionInterface.
            String escapeHatchError = expectFailure(() ->
                runtime.invokeUndeclaredExtensionOperation(
                    "dev.aither.metrics", "record",
                    ExtensionArguments.builder()
                        .put("event", Map.of(
                            "type", "chat",
                            "usage", Map.of("prompt_tokens", 1.5)))
                        .build()));
            System.out.println("escape hatch error: " + escapeHatchError);
            if (!escapeHatchError.contains("dev.aither.metrics.record")
                    || !escapeHatchError.contains("declared function")
                    || !escapeHatchError.contains("extensionInterface")) {
                throw new IllegalStateException(
                    "escape hatch error does not name the declared "
                        + "function and extensionInterface: "
                        + escapeHatchError);
            }

            String capabilityError = expectFailure(() ->
                runtime.invokeUndeclaredExtensionCapabilityOperation(
                    "metrics", "dev.aither.metrics", "config",
                    ExtensionArguments.empty()));
            System.out.println(
                "capability escape hatch error: " + capabilityError);
            if (!capabilityError.contains("dev.aither.metrics.config")
                    || !capabilityError.contains("declared function")
                    || !capabilityError.contains("extensionInterface")) {
                throw new IllegalStateException(
                    "capability escape hatch error does not name the "
                        + "declared function and extensionInterface: "
                        + capabilityError);
            }

            // The generic invoke is not an extension dispatch path.
            String genericError = expectFailure(() ->
                runtime.invoke(
                    "invoke_extension", "dev.aither.metrics", "config"));
            System.out.println("generic invoke error: " + genericError);
            if (!genericError.contains("extensionInterface")
                    || !genericError.contains(
                        "invokeUndeclaredExtensionOperation")) {
                throw new IllegalStateException(
                    "generic invoke error does not name the typed path: "
                        + genericError);
            }
            System.out.println("PASS MetricsTest");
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
