import generated.typed.TypedBaseExtension;
import generated.typed.TypedDependentExtension;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.ExtensionArguments;
import io.aither.sdk.runtime.ExtensionLoadOptions;
import io.aither.sdk.testing.FakeProvider;
import java.nio.file.Path;
import java.util.List;

// Dependency and multi-module proof with the extensions-typed fixtures
// from the Aither repo: the base implements greet in an internal module
// (example_typed_base/greeting.lua) and the dependent requires the base
// and calls it through runtime:invoke_extension. Interfaces in
// generated/typed came from GenerateTypedExtensions. Run from java/
// with the fixtures directory as the only argument.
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

            // Argument outside the declaration, sent through the dynamic
            // path because the typed handle will not compile it: the
            // error must name the function and the field.
            String argumentError = expectFailure(() ->
                runtime.invokeExtension(
                    "example.typed-base", "greet",
                    ExtensionArguments.builder()
                        .put("name", 42)
                        .build()));
            System.out.println("argument error: " + argumentError);
            if (!argumentError.contains("greet")
                    || !argumentError.contains("name")) {
                throw new IllegalStateException(
                    "argument error does not name function and field: "
                        + argumentError);
            }

            String undeclaredError = expectFailure(() ->
                runtime.invokeExtension(
                    "example.typed-base", "greet",
                    ExtensionArguments.builder()
                        .put("name", "x")
                        .put("bogus", true)
                        .build()));
            System.out.println("undeclared error: " + undeclaredError);
            if (!undeclaredError.contains("greet")
                    || !undeclaredError.contains("bogus")) {
                throw new IllegalStateException(
                    "undeclared error does not name function and field: "
                        + undeclaredError);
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
            // Fractional value in the bounded integer field, through the
            // dynamic path: the error must name the function and field.
            String fractionalError = expectFailure(() ->
                runtime.invokeExtension(
                    "example.typed-base", "count",
                    ExtensionArguments.builder()
                        .put("n", 1.5)
                        .build()));
            System.out.println("fractional error: " + fractionalError);
            if (!fractionalError.contains("count")
                    || !fractionalError.contains("n")) {
                throw new IllegalStateException(
                    "fractional error does not name function and field: "
                        + fractionalError);
            }

            String boundsError = expectFailure(() ->
                runtime.invokeExtension(
                    "example.typed-base", "count",
                    ExtensionArguments.builder()
                        .put("n", 11)
                        .build()));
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
