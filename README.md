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
  extension declaration, with no Object in the declared path.
  Declared functions only run through that handle; the
  undeclared-operation escape hatch rejects them by name.
- A minimal Spring Boot app using the published starter and service client.

## Release rule

Before any Aither release, validate here with candidate binaries: local
builds from the branch under test, not the already published packages. After
validation, restore the pointers to the published packages and record the
round, including the restoration, in [HISTORY.md](HISTORY.md). Separate
runtime failures from model limitations in the record.

Current published pointers: Java `io.github.watashi-00:aither-sdk:0.7.0`
from Maven Central and JavaScript `@aither-runtime/sdk-js@0.7.0` from npm.
The Spring app still points at the published 0.6.0 starter.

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
`MemoryCompactionTest`, `PostgresTest`, or `Main`. `Main`
is the real Ollama tool test. `PostgresTest` only runs with
`AITHERTEST_CANDIDATE=1` and the `AITHER_PG_*` variables set, so it never
fires against a database by accident.

`MetricsTest` is the main Java metrics test and it is typed, so it
currently lives at `java-candidate/MetricsTest.java`, next to the
generated interface in `java-candidate/generated/metrics/`, because
the published 0.7.0 SDK does not have `extensionInterface` yet and
`java/` must keep compiling against the published SDK. It moves to
`java/src/main/java/MetricsTest.java` after the next release
publishes the typed extension API. Until then it runs against a
candidate SDK as described under Candidate builds.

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

`postgres-test.mjs` and `multimodal-test.mjs` only run with
`AITHERTEST_CANDIDATE=1`. `pg-auth-probe.mjs` checks PostgreSQL password
authentication behavior against a real server and needs `AITHER_PG_PASSWORD`
set for the scenario under test.

`javascript/metrics-test.mjs` is the main JavaScript metrics test and
it is typed: it generates and checks `javascript/generated/metrics.d.ts`
and calls config, record, snapshot, and render through the typed
handle. It needs a candidate SDK with typed extension functions, so
it runs under Candidate builds, not against the published 0.7.0.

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
`java-candidate/MetricsTest.java` in Java, with the generated
interface in `java-candidate/generated/metrics/MetricsExtension.java`,
and `javascript/metrics-test.mjs` in JavaScript, with the generated
types in `javascript/generated/metrics.d.ts`. The typed fixture tests
are `java-candidate/TypedFixturesTest.java` and
`javascript/typed-fixtures-test.mjs`. They need a candidate SDK with
typed extension function support and the metrics extension installed
under `extensions/metrics`. For Java, point `aither.version` in
`java/pom.xml` at the candidate version in the local Maven
repository, compile with `mvn -q compile
dependency:build-classpath -Dmdep.outputFile=cp.txt` in `java/`, then
compile and run `MetricsTest` with `javac` and `java` against
`cp.txt` and `java-candidate`. For JavaScript, point
`javascript/package.json` at the candidate clone and install with
`npm install --omit=optional` so no published platform package
shadows the local prebuild, then run `node metrics-test.mjs`.
