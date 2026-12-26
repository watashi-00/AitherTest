# AitherTest

Human-flow validation project for [Aither](https://github.com/watashi-00/Aither),
its Java and JavaScript SDKs, official extensions, and
[aither-cli](https://github.com/watashi-00/aither-cli).

This is not the Aither unit test suite. It exercises the product the way a
person would: install or point at a build, run small programs against fake
and real providers, install an extension by name through the CLI, and check
that the whole flow works end to end. Tests are kept visible and results are
recorded in [HISTORY.md](HISTORY.md).

## What it validates

- Fake-provider chat, streaming, embeddings, agent loop, and memory
  compaction in both SDKs.
- Real Ollama tool calling in both SDKs.
- Out-of-the-box PostgreSQL with pgvector in both SDKs, including an
  authentication probe.
- Multimodal image input against a real vision model.
- The official metrics extension, installed by name through aither-cli,
  loaded before runtime start, and rendered as Prometheus text. The
  main metrics test in each SDK is the typed one: `MetricsTest` in
  Java and `metrics-test.mjs` in JavaScript, calling config, record,
  snapshot, and render through the typed handle generated from the
  extension declaration. The snapshot series entries stay open tables
  (`List<Map<String, Object>>` in Java, `Record<string, unknown>[]`
  in JavaScript) because their label names are dynamic, as the
  declaration states. Declared functions only run through that
  handle; the undeclared-operation escape hatch rejects them by name.
- A minimal Spring Boot app using the published starter and service client.

## Release rule

Before any Aither release, validate here with candidate binaries: local
builds from the branch under test, not the already published packages. After
validation, restore the pointers to the published packages and record the
round, including the restoration, in [HISTORY.md](HISTORY.md). Separate
runtime failures from model limitations in the record.

Current published pointers: Java `io.github.watashi-00:aither-sdk:0.8.0`
from Maven Central, JavaScript `@aither-runtime/sdk-js@0.8.0` from npm,
and the Spring app on the published 0.8.0 starter and service client.

## Prerequisites

- JDK 21 and Maven for the Java tests.
- Node.js 22 or newer for the JavaScript tests.
- Ollama for the real-model tests, with a tool-capable model
  (`AITHER_MODEL`, default `llama3.2:latest`) and a vision model for
  multimodal (`AITHER_VISION_MODEL`, default `moondream:latest`).
  `AITHER_NUM_GPU` can force CPU or GPU placement where supported.
- A disposable PostgreSQL with pgvector on loopback for the PostgreSQL
  tests. Connection settings come from `AITHER_PG_HOST`, `AITHER_PG_PORT`,
  `AITHER_PG_DATABASE`, `AITHER_PG_USER`, and `AITHER_PG_PASSWORD` in the
  environment, never from files in this repository.
- aither-cli for downloading devkits and installing official extensions
  by name.

## Layout

| Path | Contents |
| --- | --- |
| `java/` | Java SDK tests against the version in `java/pom.xml` |
| `java-candidate/` | Java tests that need a candidate SDK, kept outside the default compile |
| `javascript/` | JavaScript SDK tests against the version in `javascript/package.json` |
| `spring/` | Minimal Spring Boot app |
| `HISTORY.md` | Validation rounds and results |

Installed extensions are not kept in this repository. The `extensions/`
directory is ignored; fetch official extensions by name with aither-cli
into that directory before running the metrics tests:

```bash
aither extension install metrics
```

## Run the Java tests

```bash
cd java
mvn -q compile dependency:build-classpath -Dmdep.outputFile=cp.txt
java -cp "target/classes:$(cat cp.txt)" FakeTest
```

Replace `FakeTest` with `StreamingTest`, `EmbeddingTest`, `AgentLoopTest`,
`MemoryCompactionTest`, `PostgresTest`, `MultimodalTest`, or `Main`.
`Main` is the real Ollama tool test and `MultimodalTest` needs a vision
model in Ollama. `PostgresTest` only runs with `AITHERTEST_POSTGRES=1`
and the `AITHER_PG_*` variables set, so it never writes to a database
by accident.

`MetricsTest` is the main Java metrics test and it is typed. It
currently lives at `java-candidate/MetricsTest.java` while the typed
`loadExtension` flow is validated against a candidate SDK and Maven
plugin; it moves to `java/src/main/java/MetricsTest.java` after a
release publishes that flow. The metrics extension is a static build
dependency there: `@AitherExtensions("metrics")` on `MetricsTest`
makes the annotation processor shipped in the SDK generate the
interface during compilation, and `loadExtension` returns the typed
handle ready. Nothing is generated or compiled after the extension
is loaded.

## Run the JavaScript tests

```bash
cd javascript
npm install
node index.js
node streaming-test.mjs
node embedding-test.mjs
node agent-loop-test.mjs
node memory-compaction-test.mjs
node ollama-tool-test.mjs
node postgres-test.mjs
node multimodal-test.mjs
```

`persistence-typed-test.mjs` checks the typed persistence status and
retry results against the same disposable PostgreSQL with the outbox
write policy, under the same opt-in. `postgres-test.mjs` only runs
with `AITHERTEST_POSTGRES=1` and the
`AITHER_PG_*` variables set, so it never writes to a database by
accident. `multimodal-test.mjs` needs a vision model in Ollama.
`pg-auth-probe.mjs` checks PostgreSQL password authentication behavior
against a real server: `node pg-auth-probe.mjs <label> <ssl:true|false>
[cafile]`, with connection settings from `AITHER_PG_*` except the port,
which defaults to 55432 for the disposable probe server. It prints
`<label> OK` or `<label> ERROR` and exits 0 either way, so a scenario
matrix can run every case.

`javascript/metrics-test.mjs` is the main JavaScript metrics test and
it is typed: it generates and checks `javascript/generated/metrics.d.ts`
and calls config, record, snapshot, and render through the typed
handle. The published 0.8.0 SDK already has typed extension
functions, so it runs against the published package and under
Candidate builds.

## Run the Spring app

```bash
cd spring
mvn -q compile dependency:build-classpath -Dmdep.outputFile=cp.txt
java -cp "target/classes:$(cat cp.txt)" local.aithertest.SpringMain
```

The app uses the embedded transport with the Ollama provider and model
from `spring/src/main/resources/application.properties`. Override the
model on the command line when the default is not installed, for
example `--aither.chat.model=llama3.2:1b`.

## Candidate builds

To validate a branch before release:

1. Build the candidate locally from the Aither branch. For Java, install
   the candidate SDK into the local Maven repository under a candidate
   version and set `aither.version` in `java/pom.xml` to it. For
   JavaScript, point the dependency in `javascript/package.json` at the
   local candidate checkout with its locally built native prebuild, and
   make sure no published platform package shadows the candidate.
2. Download devkits and install extensions through aither-cli, the same
   way a user would, instead of copying artifacts by hand.
3. Run the fake, Ollama, PostgreSQL, multimodal, and metrics tests
   that apply to the change, plus the typed fixture tests.
4. Record the round in [HISTORY.md](HISTORY.md), including what did not
   run, then restore both SDK pointers to the published packages.

The typed metrics tests are the main metrics tests:
`java-candidate/MetricsTest.java` in Java and
`javascript/metrics-test.mjs` in JavaScript, with the generated types
in `javascript/generated/metrics.d.ts`. The typed fixture tests are
`java-candidate/TypedFixturesTest.java` and
`javascript/typed-fixtures-test.mjs`. They need a candidate SDK with
typed extension function support, the metrics extension installed
under `extensions/metrics`, and the `extensions-typed` fixtures from
the candidate Aither clone for the fixture tests.

The typed persistence tests are
`java-candidate/PersistenceTypedTest.java` (candidate only, the typed
retry result landed after 0.8.0) and
`javascript/persistence-typed-test.mjs`; both need the disposable
PostgreSQL opt-in and check status and retry through the outbox write
policy.

The RAG delta tests are `java-candidate/RagDeltaTest.java`
(candidate only, typed chunking, filter, and `minScore` landed after
0.8.0) and `javascript/rag-delta-test.mjs`; both check chunking and
metadata filter, inclusive `min_score`, `openai_compatible`
embeddings against a local server they start themselves,
cancellation (JavaScript `AbortSignal`, Java by closing the
Runtime), and, under the same PostgreSQL opt-in, embedding migration
and reindex from an old table and dimension into a new one,
including tombstone pruning inside and past the retention window. Without
the opt-in the migration section prints SKIP and the rest still
runs.

For Java, install the candidate SDK into the local Maven repository
under the candidate version, then build the candidate project. The
annotation processor shipped in the SDK reads the static extensions
declared with `@AitherExtensions` in the test sources and generates
the typed interfaces during compilation; no generation program runs
after an extension is loaded:

```bash
cd java-candidate
mvn -q compile dependency:build-classpath -Dmdep.outputFile=cp.txt \
  -Daither.version=<candidate-version> \
  -Dfixtures.dir=<path-to-Aither-clone>/tests/fixtures/extensions-typed
java -cp "target/classes:$(cat cp.txt)" MetricsTest
java -cp "target/classes:$(cat cp.txt)" \
  TypedFixturesTest <path-to-Aither-clone>/tests/fixtures/extensions-typed
AITHERTEST_POSTGRES=1 java -cp "target/classes:$(cat cp.txt)" \
  PersistenceTypedTest
AITHERTEST_POSTGRES=1 java -cp "target/classes:$(cat cp.txt)" \
  RagDeltaTest
java -cp "target/classes:$(cat cp.txt)" FinalDeltaTest
```

For JavaScript, point `javascript/package.json` at the candidate
clone and install with `npm install --omit=optional` so no published
platform package shadows the local prebuild, then:

```bash
node metrics-test.mjs
node rag-delta-test.mjs
node final-delta-test.mjs
node typed-fixtures-test.mjs ../../Aither/tests/fixtures/extensions-typed
```

The performance and adoption delta tests are
`java-candidate/PerfAdoptionDeltaTest.java` and
`javascript/perf-adoption-delta-test.mjs`; both run sustained
sequential and parallel fake-provider turns under a small
concurrency bound and check that usage snapshot arrays stay arrays
across the boundary. The pool headroom and shared array metatable
themselves are gated deterministically in the Aither tree by
`tests/runtime/lua/runtime/perf_budget_test.lua`.

`metrics-test.mjs` rewrites `javascript/generated/metrics.d.ts`;
check the diff before keeping the result. The fixtures path above
assumes an Aither clone next to this repository; pass the real path
when the candidate clone lives elsewhere.
