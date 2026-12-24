import io.aither.sdk.runtime.AitherExtensions;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.ExtensionArguments;
import io.aither.sdk.runtime.ExtensionLoadOptions;
import io.aither.sdk.testing.FakeProvider;
import java.nio.file.Path;
import java.util.List;

// Dependency and multi-module proof with the extensions-typed fixtures
// from the Aither repo: the base implements greet in an internal module
// (example_typed_base/greeting.lua) and the dependent requires the base
// and calls it through runtime:invoke_extension. The interfaces are
// generated during compilation by the SDK annotation processor from
// the fixture declarations; pom.xml only tells the processor where
// the fixtures live. Run with the fixtures directory as the only
// argument.
@AitherExtensions({"base", "dependent"})
public class TypedFixturesTest {
    public static void main(String[] args) {
        if (args.length != 1) {
            throw new IllegalArgumentException(
                "usage: TypedFixturesTest <extensions-typed fixtures dir>");
        }
        AitherRuntime runtime = AitherRuntime.builder()
            .chatProvider(FakeProvider.chat(List.of(
                FakeProvider.respond("typed fixtures ok"))))
            .build();
        try (runtime) {
            runtime.loadExtensions(
                ExtensionLoadOptions.builder()
                    .localDirectory(Path.of(args[0]))
                    .enable("example.typed-base")
                    .enable("example.typed-dependent")
                    .build());
            runtime.start();

            TypedBaseExtension base = runtime.extensionInterface(
                "example.typed-base", TypedBaseExtension.class);
            TypedBaseExtension.GreetResult greeted = base.greet(
                new TypedBaseExtension.GreetParams(true, "Watashi"));
            System.out.println("greet greeting=" + greeted.greeting()
                + " tags=" + greeted.tags());
            if (!"Hello, Watashi!".equals(greeted.greeting())
                    || !greeted.tags().contains("multi-module")) {
                throw new IllegalStateException(
                    "unexpected greet result: " + greeted);
            }

            TypedBaseExtension.CountResult counted = base.count(
                new TypedBaseExtension.CountParams(3));
            System.out.println("count n=" + counted.n());
            if (counted.n() != 3) {
                throw new IllegalStateException(
                    "unexpected count result: " + counted);
            }

            TypedDependentExtension dependent = runtime.extensionInterface(
                "example.typed-dependent", TypedDependentExtension.class);
            TypedDependentExtension.GreetViaBaseResult viaBase =
                dependent.greetViaBase(
                    new TypedDependentExtension.GreetViaBaseParams("base"));
            System.out.println("greetViaBase greeting="
                + viaBase.greeting());
            if (!"Hello, base!".equals(viaBase.greeting())) {
                throw new IllegalStateException(
                    "unexpected greetViaBase result: " + viaBase);
            }

            // Declared functions only run through the typed handle. The
            // undeclared escape hatch rejects greet before argument
            // validation, even with an argument the declaration would
            // refuse, and names the declared function and
            // extensionInterface.
            String escapeHatchError = expectFailure(() ->
                runtime.invokeUndeclaredExtensionOperation(
                    "example.typed-base", "greet",
                    ExtensionArguments.builder()
                        .put("name", 42)
                        .build()));
            System.out.println("escape hatch error: " + escapeHatchError);
            if (!escapeHatchError.contains("example.typed-base.greet")
                    || !escapeHatchError.contains("declared function")
                    || !escapeHatchError.contains("extensionInterface")) {
                throw new IllegalStateException(
                    "escape hatch error does not name the declared "
                        + "function and extensionInterface: "
                        + escapeHatchError);
            }

            // Return value violating the declaration, through the typed
            // handle itself.
            String returnError = expectFailure(base::mismatch);
            System.out.println("return error: " + returnError);
            if (!returnError.contains("mismatch")
                    || !returnError.contains("count")) {
                throw new IllegalStateException(
                    "return error does not name function and field: "
                        + returnError);
            }
            // The escape hatch rejects the declared count the same way.
            String countEscapeError = expectFailure(() ->
                runtime.invokeUndeclaredExtensionOperation(
                    "example.typed-base", "count",
                    ExtensionArguments.builder()
                        .put("n", 1.5)
                        .build()));
            System.out.println(
                "count escape hatch error: " + countEscapeError);
            if (!countEscapeError.contains("example.typed-base.count")
                    || !countEscapeError.contains("declared function")
                    || !countEscapeError.contains("extensionInterface")) {
                throw new IllegalStateException(
                    "count escape hatch error does not name the declared "
                        + "function and extensionInterface: "
                        + countEscapeError);
            }

            // Out-of-bounds value in the bounded integer field, through
            // the typed handle itself: the error must name the function
            // and the field.
            String boundsError = expectFailure(() ->
                base.count(new TypedBaseExtension.CountParams(11)));
            System.out.println("bounds error: " + boundsError);
            if (!boundsError.contains("count")
                    || !boundsError.contains("n")) {
                throw new IllegalStateException(
                    "bounds error does not name function and field: "
                        + boundsError);
            }
            System.out.println("PASS TypedFixturesTest");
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
