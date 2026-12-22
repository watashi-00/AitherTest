import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.ExtensionCodegen;
import io.aither.sdk.runtime.ExtensionDeclaration;
import io.aither.sdk.runtime.ExtensionLoadOptions;
import io.aither.sdk.testing.FakeProvider;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

// Generates the typed Java interfaces from the declarations captured at
// load time, the way a host application would after installing an
// extension. Run from java/ with the candidate SDK on the classpath:
//
//   java -cp "target/classes:$(cat cp.txt):../java-candidate" \
//       GenerateTypedExtensions \
//       ~/projects/Aither-typed-ext/tests/fixtures/extensions-typed
//
// Writes generated sources under ../java-candidate/generated/.
public class GenerateTypedExtensions {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            throw new IllegalArgumentException(
                "usage: GenerateTypedExtensions <extensions-typed fixtures dir>");
        }
        Path fixtures = Path.of(args[0]);
        AitherRuntime runtime = AitherRuntime.builder()
            .chatProvider(FakeProvider.chat(List.of(
                FakeProvider.respond("generate ok"))))
            .build();
        try (runtime) {
            runtime.loadExtensions(
                ExtensionLoadOptions.builder()
                    .localDirectory(Path.of("..", "extensions"))
                    .localDirectory(fixtures)
                    .enable("dev.aither.metrics")
                    .enable("example.typed-base")
                    .enable("example.typed-dependent")
                    .configure("dev.aither.metrics", "labels",
                        Map.of("service", "aithertest"))
                    .build());
            generate(runtime, "dev.aither.metrics",
                "generated.metrics", "MetricsExtension");
            generate(runtime, "example.typed-base",
                "generated.typed", "TypedBaseExtension");
            generate(runtime, "example.typed-dependent",
                "generated.typed", "TypedDependentExtension");
            System.out.println("PASS GenerateTypedExtensions");
        }
    }

    private static void generate(
        AitherRuntime runtime,
        String extensionName,
        String packageName,
        String interfaceName
    ) throws Exception {
        ExtensionDeclaration declaration =
            runtime.extensionDeclaration(extensionName);
        if (declaration == null) {
            throw new IllegalStateException(
                "no declaration captured for " + extensionName);
        }
        String source = ExtensionCodegen.javaSource(
            extensionName, declaration, packageName, interfaceName);
        Path directory = Path.of("..", "java-candidate");
        for (String part : packageName.split("\\.")) {
            directory = directory.resolve(part);
        }
        Files.createDirectories(directory);
        Path file = directory.resolve(interfaceName + ".java");
        Files.writeString(file, source);
        System.out.println("generated " + file.normalize()
            + " functions=" + declaration.functionNames());
    }
}
