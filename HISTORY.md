# Validation history

Record of AitherTest validation rounds: what ran, against which candidate
or published packages, and what did not run. New rounds are appended here
so the README stays focused on how to run the project.

### 2026-12-21, recreation on Ubuntu

Structure recreated in ~/projects/AitherTest with the published 0.6.0
packages in both SDKs. Ollama had no models, llama3.2:1b downloaded at
1.3 GB.

Ran on the machine, Ubuntu, JDK 21, Node 26 via nvm:
- Java: FakeTest, StreamingTest, EmbeddingTest, AgentLoopTest, and
  MemoryCompactionTest green with the fake provider. Main with real Ollama
  called get_weather and answered 18C on the second attempt, the first was
  a limitation of the 1b model, which did not call the tool.
- JavaScript: index.js, streaming, embedding, agent loop, and memory and
  compaction green with the fake provider. ollama-tool-test with real
  Ollama called get_weather and answered 18C.
- The GPU had 5768 of 6141 MiB used by the local chatbot, Ollama on CUDA
  crashed with out of memory in both SDKs. The real tool ran on CPU with
  AITHER_NUM_GPU=0. On 0.6.0 the option goes flat, num_gpu directly,
  without the options sub-table.

Did not run: real PostgreSQL and multimodal, guarded by
AITHERTEST_CANDIDATE=1 because they landed on main after 0.6.0. Minimal
Spring app created and compiled, not executed in this round.

### 2026-12-22, PR #255 candidate

Local candidate build from the test/scheduler-native-stress branch, commit
6eaf8c2, in both SDKs. Java installed in the local Maven repository as
0.6.0-pr255, JavaScript pointing at the candidate clone with a linux-x64
prebuild generated on the machine. After validation the pointers went back
to the published 0.6.0 packages.

Test fixes in this round: MultimodalTest used imageBase64 and
ChatMessage.user with a list, the real API is imageData and userParts.
PostgresTest and postgres-test were missing dimensions 8 in the PostgreSQL
config. scene.png assets created in java/assets and javascript/assets,
moondream model downloaded in Ollama.

Ran on the machine, Ubuntu, JDK 21, Node 26 via nvm:
- Candidate Java: FakeTest, StreamingTest, EmbeddingTest, AgentLoopTest,
  and MemoryCompactionTest green with the fake provider. Main with Ollama
  llama3.2:1b called get_weather and answered 18C. PostgresTest green with
  disposable pgvector on loopback, match pg-intro and a turn with the
  session store. MultimodalTest with moondream described the scene, house,
  sun, blue sky, and green grass.
- Candidate JavaScript: index, streaming, embedding, agent loop, and
  memory and compaction green with the fake provider. ollama-tool-test
  with llama3.2:1b called get_weather and answered 18C. postgres-test green
  on the same pgvector. multimodal-test with moondream described the scene
  correctly.

Did not run: minimal Spring app, out of scope for this round. No runtime
failure found. The two initial failures were in the tests, outdated API
and incomplete config, fixed and rerun.

### 2026-12-22, main 78363de candidate

Local candidate build from main, commit 78363de, including #255, #256,
#257, and #259, in both SDKs. Java installed in the local Maven repository
as 0.6.0-main, JavaScript pointing at the candidate clone with a linux-x64
prebuild generated on the machine. After validation the pointers went back
to the published 0.6.0 packages.

Important finding: the Java SDK testCompile on main does not compile.
JniBoundarySmokeTest line 1219, from #255, still calls chatProvider with a
Map, an overload removed in #257. The #257 CI skipped Java because of the
cancelled macOS job dependency, so nobody saw it. The candidate jar was
built with maven.test.skip, the main code compiles and runs. Fix pending in
the repository, outside AitherTest.

Test adjustments in this round for the new #257 API: EmbeddingTest,
MemoryCompactionTest, and PostgresTest migrated from the Map overloads to
typed EmbeddingProviderConfig, VectorStoreConfig, and SessionStoreConfig.
Main migrated from an options Map to ChatOptions. In the first JS battery
the published platform package inside the candidate clone contaminated the
native library and postgres-test failed with a null random_bytes. Package
removed, JS battery rerun clean against the candidate prebuild.

Ran on the machine, Ubuntu, JDK 21, Node 26 via nvm:
- Candidate Java: FakeTest, StreamingTest, EmbeddingTest, AgentLoopTest,
  and MemoryCompactionTest green with the fake provider. Main with Ollama
  llama3.2:1b called get_weather and answered 18C. PostgresTest green with
  disposable pgvector on loopback, match pg-intro and a turn with the
  session store. MultimodalTest with moondream described the scene, house,
  sun, blue sky, and green grass.
- Candidate JavaScript: index, streaming, embedding, agent loop, and
  memory and compaction green with the fake provider. ollama-tool-test
  with llama3.2:1b called get_weather and answered 18C. postgres-test green
  on the same pgvector. multimodal-test with moondream described the scene
  correctly.

Did not run: minimal Spring app, out of scope, and the Java SDK
testCompile, which does not compile on main per the finding above. No
runtime failure found in either SDK.

### 2026-12-22, PR #264 candidate

Local candidate build from the fix/postgres-password-auth-tls branch,
commit 8926e2d, fix for #261, in both SDKs. Native library compiled on the
machine with Lua 5.5.1, Java installed in the local Maven repository as
0.6.0-pr264, JavaScript pointing at the candidate clone with aither_napi.node
generated in build/native. After validation the pointers went back to the
published 0.6.0 packages.

Ran on the machine, Ubuntu, JDK 21, Node 26 via nvm:
- Candidate Java: FakeTest, StreamingTest, EmbeddingTest, AgentLoopTest,
  MemoryCompactionTest, and PostgresTest green. MultimodalTest with
  moondream described the scene. Main with Ollama llama3.2:1b called
  get_weather and answered 18C, with AITHER_MODEL=llama3.2:1b, the default
  llama3.2:latest is not installed. One Main run came out without a tool
  call due to 1b model variance, rerun green.
- Candidate JavaScript: index, streaming, embedding, agent loop, memory
  and compaction, postgres-test, and multimodal-test green.
  ollama-tool-test with llama3.2:1b called get_weather, 18C.
- Real PostgreSQL, disposable pgvector pg16 on loopback, pg-auth-probe.mjs
  probe on the candidate JS SDK: SCRAM without TLS OK. A server asking for
  cleartext without TLS was refused with an explicit error naming cleartext
  and ssl = true, before sending the password. MD5 without TLS refused the
  same way. ssl = true against a server without TLS failed explicitly. TLS
  with a self-signed certificate and ssl_ca_file: SCRAM OK, cleartext over
  TLS OK, MD5 over TLS OK. A client without ssl against hostssl was
  rejected by the server.

Did not run: minimal Spring app, out of scope. PLUS is not directly
observable on the real server, channel_binding is a client parameter on
PostgreSQL 16, the SCRAM-SHA-256-PLUS selection stays proven by the PR CI
fake server. No runtime failure found.

### 2026-12-22, full battery on main b27caf4

Local battery in human flow before the next changes and the release
evaluated for 2026-12-24. Local candidates from main b27caf4, Java as
0.7.0-main-20261222 in the local Maven repository and JS pointing at the
candidate clone without the published platform package. Metrics 0.1.0
extension installed by name through the candidate aither-cli from PR #8
into extensions/metrics, SHA-256 verified. MetricsTest and
metrics-test.mjs tests created and kept.

Finding reproduced in both SDKs: loading the extension before start, the
order required to register the event callback, was rejected. Java threw
Runtime has not been started and JavaScript rejected the created state.
Fix in Aither PR #276, unmerged. Other battery failures: exit code of the
CLI status JSON with the service offline, aither-cli PR #9, and an
instantaneous queue assertion in the worker pool test, Aither PR #275,
both unmerged.

Ran until the interruption: candidate CLI with build, vet, tests, doctor,
devkit list and a real download with checksum, extension list, install,
check, scaffold, and TUI via PTY across the four tabs with the filter
popup. Runtime with test-all.sh green on the second run, CTest 8/8, Lua
suite with 45 files, Java with 122 tests and conformance 49/49, JS with
92/92 and conformance 49/49. Metrics installed through the CLI and check
current.

Not yet run: full AitherTest battery in both SDKs with fake, real Ollama,
real PostgreSQL, and real multimodal, metrics loaded in the candidate SDKs
after the PR #276 fix, the extension Lua tests, release assets and
rockspec, online service in the CLI. Battery interrupted by a security
check awaiting Watashi's explicit confirmation to process the candidate
content. Pointers restored to the published 0.7.0 packages in both SDKs,
candidate node_modules removed.

### 2026-12-22, full battery closure

With Watashi's explicit confirmation to run the candidates, the battery was
resumed and closed on his machine. Candidates: Java 0.7.0-main-20261222 in
the local Maven repository with the PR #276 fix, and JavaScript from the
candidate clone with the same fix and a local linux-x64 prebuild, without
the published platform package in the path. Metrics 0.1.0 extension
installed by name through aither-cli into extensions/metrics.

Ran and passed:
- Extension: Lua tests, manifest validation, syntax of every Lua file,
  metrics-v0.1.0 release assets downloaded back with SHA-256 checked and
  content identical to the repository, rockspec parsed with package,
  version, tag, and modules checked.
- Candidate Java: FakeTest, StreamingTest, EmbeddingTest, AgentLoopTest,
  MemoryCompactionTest, and MetricsTest with the fake provider, metrics
  loaded before start with registered=true and Prometheus render with
  aither_events_total and the label service=aithertest. Main with Ollama
  llama3.2:1b called get_weather and answered 18C. PostgresTest green with
  disposable pgvector pg16 on loopback. MultimodalTest with moondream
  described the scene.
- Candidate JavaScript: index, streaming, embedding, agent loop, memory
  and compaction, and metrics-test green, metrics loaded before start and
  rendering. ollama-tool-test with llama3.2:1b called get_weather and
  answered 18C. postgres-test green on the same pgvector. multimodal-test
  with moondream described the scene.
- Online service: candidate Lua service on 127.0.0.1:18080 with the metrics
  extension loaded through the configuration, health and readiness green,
  aither-cli status healthy, doctor --deep with every check passing
  including the chat round trip, chat through the CLI answering with
  llama3.2:1b, and GET /metrics at 200 with HTTP and chat counters. The
  first configuration attempt used a fake embedding, rejected at startup
  for having no asynchronous worker transport; configuration fixed to the
  Ollama provider, no runtime defect.

Pointers restored to the published 0.7.0 packages in both SDKs, candidate
node_modules removed, and the disposable PostgreSQL container removed at
the end.

Did not run: minimal Spring app, out of scope, LuaRocks publication, merge
of any PR. PRs #275, #276, aither-cli#8, and aither-cli#9 remain open
awaiting his decision.

### 2026-12-22, typed extension function declaration

Proof of the Aither feat/typed-extension-functions branch, PR #277 stacked
on #276, commit d93ca57, with metrics 0.2.0 from the
feat/metrics-functions-declaration branch of aither-extensions, PR #1,
commit 6ac1df5. Candidate clone in ~/projects/Aither-typed-ext, native
library compiled on the machine with Lua 5.5.1 and the Node-API addon in
the same build, Java installed in the local Maven repository as
0.7.0-typed-20261222 with the SDK suite green, 110 tests, and JavaScript
pointing at the candidate clone with a local linux-x64 prebuild, without
the published platform package in the path and without a staged runtime.
Metrics 0.2.0 was installed into extensions/metrics from the branch clone
in ~/projects/aither-extensions, replacing 0.1.0, because the 0.2.0 release
does not exist yet. Loaded before start in both SDKs.

New tests kept: java-candidate/GenerateTypedExtensions.java, which
generates the interfaces from the declaration captured at load time,
java-candidate/generated with MetricsExtension, TypedBaseExtension, and
TypedDependentExtension, java-candidate/TypedMetricsTest.java and
java-candidate/TypedFixturesTest.java, outside the Maven build because the
typed API does not exist in the published 0.7.0,
javascript/typed-metrics-test.mjs, javascript/typed-fixtures-test.mjs, and
the generated .d.ts in javascript/generated/metrics.d.ts. To run again
with a candidate: point java/pom.xml at the candidate version in the local
Maven repository, compile the generator and the tests with javac against
cp.txt and java-candidate, and in JavaScript point package.json at the
candidate clone and install with npm install --omit=optional so the
published platform package does not contaminate the prebuild.

Ran on the machine, Ubuntu, JDK 21, Node 26 via nvm:
- Candidate Java: GenerateTypedExtensions captured the declarations of
  dev.aither.metrics with config, record, render, and snapshot, of
  example.typed-base with greet and mismatch, and of
  example.typed-dependent with greet_via_base, generating the three
  interfaces. TypedMetricsTest compiled against the generated interface
  and called typed config, record with nested event, usage, and cost,
  snapshot, and render through runtime.extensionInterface, with no Object
  or raw Map in the test code, with registered=true, recorded=true,
  snapshot with recordedEvents=2, and render with aither_events_total.
  TypedFixturesTest loaded the extensions-typed fixtures through
  loadExtensions, called greet from the multi-module base with
  Hello, Watashi! and the tags typed and multi-module, and greetViaBase
  from the dependent with Hello, base!, proving the dependency through
  runtime:invoke_extension. Explicit errors naming function and field:
  greet with a numeric name, greet with an undeclared bogus field, and
  mismatch with a string count return. Dynamic MetricsTest and FakeTest
  also green against the candidate and metrics 0.2.0.
- Candidate JavaScript: typed-metrics-test loaded metrics before start
  through loadExtensions, called config, record, snapshot, and render
  through runtime.extensionInterface, with the label service=aithertest in
  config and render, and generateExtensionTypes emitted
  javascript/generated/metrics.d.ts with the MetricsExtension interface,
  the four methods, and the params and result types checked in the test.
  Errors naming function and field: render with a string now and render
  with a bogus field. typed-fixtures-test loaded the fixtures through
  loadExtensions, called typed greet and greet_via_base, and proved the
  same three fixture errors, argument, undeclared field, and return.
  Dynamic metrics-test also green.

Pointers restored to the published 0.7.0 packages in both SDKs, candidate
node_modules and package-lock removed, and Java recompiled against the
published 0.7.0. The installed metrics remains the branch 0.2.0, with
functions.lua and the internal module aither_metrics/config.lua.

Did not run: full battery with real Ollama, PostgreSQL, and multimodal,
out of scope for this proof, which used the fake provider in both SDKs.
Minimal Spring app also out of scope. No runtime failure found, no merge,
no release, and nothing published.

### 2026-12-22, explicit integer and float in the typed declaration

Delta over the previous typed declaration proof, for the explicit integer
and float fix, generic number, and min and max on numeric types. New
heads: Aither feat/typed-extension-functions commit 50de31a,
aither-extensions feat/metrics-functions-declaration commit 5bf1054.
Candidate clone in ~/projects/Aither-typed-ext updated by fast-forward from
d93ca57 to 50de31a and metrics installed in extensions/metrics updated from
the branch clone in ~/projects/aither-extensions, checked identical to the
clone. Rebuild following the same pattern as the previous proof:
incremental native build with no new ninja work, because the delta does
not touch C, JS linux-x64 prebuild refreshed from build/native, Java
reinstalled in the local Maven repository as 0.7.0-typed-20261222 with the
SDK suite green, 110 tests, and JavaScript pointing at the candidate clone
with npm install --omit=optional, without the published platform package
in the path.

In metrics, port became integer with min 1 and max 65535, counters and
tokens integer, and now, window, timestamp, duration, and cost amount
float. The base fixture gained the count function with integer bounded
from 0 to 10. Kept tests updated: record usage in Java with Long, typed
count in the fixtures of both SDKs, fractional value in an integer field
and out-of-bounds value in the fixtures of both SDKs, fractional
prompt_tokens in the metrics record in both SDKs, and port number in the
generated .d.ts assertions.

Ran on the machine, Ubuntu, JDK 21, Node 26 via nvm:
- Candidate Java: GenerateTypedExtensions regenerated the three
  interfaces from the declaration captured at load time. In the generated
  metrics interface, checked in the source: ConfigResult with int port and
  long recordedEvents, SnapshotResult with long recordedEvents, long
  counters, windowSeconds and generatedAt double, usage with Long, and
  cost amount and durationMs Double. TypedMetricsTest called typed config,
  record, snapshot, and render, with port=9464, registered=true,
  recorded=true, snapshot with recordedEvents=2, and render with
  aither_events_total. TypedFixturesTest called typed greet, count with
  n=3, and greetViaBase. Explicit errors naming function and field:
  record with fractional prompt_tokens, argument
  event.usage.prompt_tokens must be integer, got fractional number 1.5;
  count with fractional n, argument n must be integer, got fractional
  number 1.5; count with n=11, argument n must be at most 10. Dynamic
  MetricsTest and FakeTest also green against the candidate and the new
  metrics.
- Candidate JavaScript: typed-metrics-test loaded metrics before start,
  called config, record, snapshot, and render through the typed handle,
  with the label service=aithertest, recorded_events=2 in the snapshot,
  and render with aither_events_total, and generateExtensionTypes emitted
  javascript/generated/metrics.d.ts with port: number and
  recorded_events: number checked in the test. Errors naming function and
  field: render with a string now, now argument now must be float, render
  with a bogus field, and record with fractional prompt_tokens, argument
  event.usage.prompt_tokens must be integer, got fractional number 1.5.
  typed-fixtures-test called typed greet, count with n=3, and
  greet_via_base and proved the same fixture errors, including fractional
  count and out-of-bounds count with the same messages as Java. Dynamic
  metrics-test also green.

Pointers restored to the published 0.7.0 packages in both SDKs, candidate
node_modules and package-lock removed, compiled java-candidate classes
removed, and Java recompiled against the published 0.7.0. The installed
metrics remains the branch 0.2.0, now with explicit integer and float in
functions.lua.

Did not run: full battery with real Ollama, PostgreSQL, and multimodal,
out of scope for this proof, which used the fake provider in both SDKs.
Minimal Spring app also out of scope. The aither-cli head 2a3df3f did not
enter this proof. No runtime failure found, no merge, no release, and
nothing published.

### 2026-12-22, declared extension functions only through the typed handle

Delta over the explicit integer and float proof, for PR #278 on
fix/declared-extension-typed-only, commit ad613bf, stacked on the typed
extension functions branch. The generic extension invoke methods are gone
from both SDKs. Declared functions only run through the typed handle from
extensionInterface. The new undeclared-operation escape hatches,
invokeUndeclaredExtensionOperation and
invokeUndeclaredExtensionCapabilityOperation, reject declared functions
by name, and the generic invoke rejects extension dispatch methods.

Candidate clone in ~/projects/Aither-typed-ext updated to ad613bf.
Incremental native build with no new ninja work, because the delta does
not touch C. JavaScript linux-x64 prebuild refreshed from build/native,
hashes checked identical. Java candidate installed in the local Maven
repository as 0.7.0-typedonly-20261222 with the SDK suite green, 110
tests. JavaScript pointing at the candidate clone with
npm install --omit=optional, symlinked to the clone, without the
published platform package in the path. Metrics extension 0.2.0 already
installed in extensions/metrics.

Kept tests updated: the generic MetricsTest.java and metrics-test.mjs
were removed because they duplicated the typed metrics tests through the
removed generic path, and the README references went with them.
TypedMetricsTest and TypedFixturesTest now assert that the escape hatch
rejects a declared function before argument validation, naming the
declared function and extensionInterface, instead of using the generic
path to prove argument validation. The return mismatch and the
out-of-bounds count still run through the typed handle.
typed-metrics-test.mjs gained the same escape hatch, capability escape
hatch, and generic invoke rejection asserts. No generic extension invoke
call remains in this repository.

Ran on the machine, Ubuntu, JDK 21, Node 26 via nvm:
- Candidate Java: TypedMetricsTest called typed config, record, snapshot,
  and render, with port=9464, registered=true, recorded=true, snapshot
  with recordedEvents=2, and render with aither_events_total. Escape
  hatch error: Extension operation dev.aither.metrics.record is a
  declared function; call it through extensionInterface instead of the
  undeclared operation escape hatch. The capability escape hatch
  rejected dev.aither.metrics.config the same way, and the generic
  invoke rejected invoke_extension naming extensionInterface and
  invokeUndeclaredExtensionOperation. TypedFixturesTest called typed
  greet, count with n=3, and greetViaBase, proved the escape hatch
  rejection for example.typed-base.greet and example.typed-base.count,
  the return mismatch naming mismatch and count through the typed
  handle, and the out-of-bounds count naming count and n through the
  typed handle. FakeTest green as sanity, content 18C in Springfield.
- Candidate JavaScript: typed-metrics-test loaded metrics before start,
  called config, record, snapshot, and render through the typed handle,
  with the label service=aithertest, recorded_events=2 in the snapshot,
  and render with aither_events_total. Argument, undeclared field, and
  fractional integer errors still name function and field through the
  typed handle. Escape hatch error: Extension operation
  dev.aither.metrics.render is a declared function; call it through
  extensionInterface instead of the undeclared operation escape hatch.
  The capability escape hatch and the generic invoke were rejected the
  same way as in Java. typed-fixtures-test called typed greet, count
  with n=3, and greet_via_base and proved the argument, undeclared
  field, return, fractional, and bounds errors.
- Candidate Lua suite with the Lua 5.5.1 interpreter from the candidate
  clone and LUA_CPATH pointing at build/native: 44 of 45 test files
  passed. tests/runtime/lua/runtime/runtime_test.lua failed at line
  1142, the new declared dispatch assert, which expects the greeting
  Hello, typed without the trailing period the fixture returns when
  excited is absent. Reproduced in isolation: invoke_declared_extension
  returns Hello, typed. with the period, so the candidate test
  expectation is wrong, not the dispatch. The remaining 15 files after
  it were run separately and all passed. The system Lua 5.4 cannot load
  the native modules built for Lua 5.5, version mismatch 505.0 against
  504.0, which is why the clone interpreter was used.

Pointers restored to the published 0.7.0 packages in both SDKs,
candidate node_modules and package-lock removed, compiled
java-candidate classes removed, and Java recompiled against the
published 0.7.0. The installed metrics remains 0.2.0.

Did not run: full battery with real Ollama, PostgreSQL, and multimodal,
out of scope for this proof, which used the fake provider in both SDKs.
Minimal Spring app also out of scope. No merge in the Aither repository,
no release, and nothing published. The Lua suite failure above belongs
to the candidate branch test expectation and was not fixed here.

### 2026-12-22, MetricsTest as the main typed metrics test

Correction to the previous round: removing the generic metrics tests
also removed the MetricsTest name. The typed tests are now the main
metrics tests in both SDKs, renamed without duplication.
java-candidate/TypedMetricsTest.java became
java-candidate/MetricsTest.java and javascript/typed-metrics-test.mjs
became javascript/metrics-test.mjs. Both call config, record,
snapshot, and render through the typed handle from extensionInterface,
Java with the generated records in
java-candidate/generated/metrics/MetricsExtension.java and JavaScript
generating and checking javascript/generated/metrics.d.ts, keeping
the escape hatch rejection asserts. No generic extension invoke
call remains in the repository. The Java test stays in java-candidate because the
published 0.7.0 SDK does not have extensionInterface yet; it moves to
java/src/main/java/MetricsTest.java after the next release publishes
the typed extension API, as the README now states.

Candidates from fix/declared-extension-typed-only at head 30ccf3b.
Since ad613bf the branch only gained a Lua test expectation fix, a
Java test cleanup, and a docs note, with no SDK code change, so the
Java candidate already installed in the local Maven repository as
0.7.0-typedonly-20261222 remained valid for the current head and was
reused. JavaScript pointed at the candidate clone in
~/projects/Aither-typed-ext with npm install --omit=optional,
symlinked to the clone, local linux-x64 prebuild, and no published
platform package in the path. Metrics extension 0.2.0 already
installed in extensions/metrics.

Ran on the machine, Ubuntu, JDK 21, Node 26 via nvm:
- Candidate Java: MetricsTest compiled with javac against the
  candidate SDK and the generated interface, then called typed
  config with port=9464 and registered=true, record with
  recorded=true, snapshot with recordedEvents=2, and render with
  aither_events_total. The escape hatch rejected
  dev.aither.metrics.record, the capability escape hatch rejected
  dev.aither.metrics.config, and the generic invoke rejected
  invoke_extension, each naming the declared function or the typed
  path. PASS MetricsTest.
- Candidate JavaScript: metrics-test.mjs loaded metrics before start,
  generated javascript/generated/metrics.d.ts and checked the
  MetricsExtension interface with config, record, snapshot, and
  render, then called all four through the typed handle with the
  label service=aithertest, recorded_events=2 in the snapshot, and
  render with aither_events_total. Argument, undeclared field, and
  fractional integer errors still name function and field. The escape
  hatch rejected dev.aither.metrics.render, the capability escape
  hatch rejected dev.aither.metrics.config, and the generic invoke
  rejected invoke_extension. PASS metrics-test. The generated .d.ts
  came out identical to the committed one.

Pointers restored to the published 0.7.0 packages in both SDKs,
candidate node_modules and package-lock removed, compiled
java-candidate classes removed, and Java recompiled against the
published 0.7.0 as sanity.

Did not run: full battery with real Ollama, PostgreSQL, and
multimodal, out of scope for this rename, which used the fake
provider in both SDKs. Minimal Spring app also out of scope. No
merge in any other repository, no release, and nothing published.

### 2026-12-22, short generated type names in the metrics interface

Delta over the MetricsTest rename round, for the short generated type
names fix on fix/declared-extension-typed-only, commit b7f0ede. Nested
generated types now carry only the field name instead of stacking the
whole path: the metrics record call takes RecordParams with an Event,
and Event carries a Cost and a Usage, in both the generated Java
interface and the generated .d.ts. Params and result types keep the
function name plus the suffix.

Candidate clone in ~/projects/Aither-typed-ext updated by fast-forward
from 30ccf3b to b7f0ede. Java rebuilt because ExtensionCodegen and
ExtensionDeclaration changed, installed in the local Maven repository
as 0.7.0-shortnames-20261222 with the SDK suite green, 112 tests.
JavaScript pointing at the candidate clone with
npm install --omit=optional, symlinked to the clone, local linux-x64
prebuild with the same hash as build/native, and no published
platform package in the path. Metrics extension 0.2.0 already
installed in extensions/metrics.

GenerateTypedExtensions regenerated the three Java interfaces; only
the metrics interface changed, the typed fixture interfaces came out
identical, since their generated names were already short.
MetricsTest.java now builds Event, Cost, and Usage, and
metrics-test.mjs checks the short names in the generated .d.ts. No
stacked generated name remains in this repository. TypedFixturesTest
and typed-fixtures-test.mjs were checked for old generated names and
needed no change.

Ran on the machine, Ubuntu, JDK 21, Node 26 via nvm:
- Candidate Java: MetricsTest called typed config with port=9464 and
  registered=true, record with recorded=true, snapshot with
  recordedEvents=2, and render with aither_events_total. The escape
  hatch rejected dev.aither.metrics.record, the capability escape
  hatch rejected dev.aither.metrics.config, and the generic invoke
  rejected invoke_extension. PASS MetricsTest. TypedFixturesTest
  also green, greet, count, and greetViaBase through the typed
  handle. PASS TypedFixturesTest.
- Candidate JavaScript: metrics-test.mjs generated
  javascript/generated/metrics.d.ts with Event, Cost, and Usage,
  then called config, record, snapshot, and render through the typed
  handle with the label service=aithertest, recorded_events=2 in the
  snapshot, and render with aither_events_total. Argument, undeclared
  field, and fractional integer errors still name function and field.
  The escape hatch rejected dev.aither.metrics.render, the
  capability escape hatch rejected dev.aither.metrics.config, and
  the generic invoke rejected invoke_extension. PASS metrics-test.
  typed-fixtures-test also green. PASS typed-fixtures-test.

Pointers restored to the published 0.7.0 packages in both SDKs,
candidate node_modules and package-lock removed, compiled
java-candidate classes removed, and Java recompiled against the
published 0.7.0 as sanity.

Did not run: full battery with real Ollama, PostgreSQL, and
multimodal, out of scope for this rename, which used the fake
provider in both SDKs. Minimal Spring app also out of scope. No
merge in any other repository, no release, and nothing published.

### 2026-12-22, audit closure

Full audit of this repository with executed reproduction, on the
machine, Ubuntu, JDK 21, Node 26 via nvm, plus the published
JavaScript battery on Node 24 in a clean clone. Findings fixed in
this round: the Spring app still pointed at the published 0.6.0
starter and service client while the SDK pointers were on 0.7.0, now
0.7.0 everywhere; `SpringMain` sat in the default package, so the
app compiled but failed to start with a `jakarta.servlet.Filter`
`NoClassDefFoundError` from the default-package component scan, now
in `local.aithertest` and executed against Ollama; the PostgreSQL
and multimodal tests still carried candidate guards from the 0.6.0
era, now PostgreSQL is an explicit `AITHERTEST_POSTGRES=1` opt-in
against a disposable database, multimodal runs against the
published packages, and the Java `MultimodalTest` moved into
`java/src/main/java`; `pg-auth-probe.mjs` ignored the `AITHER_PG_*`
connection settings and always dialed port 55432, reproduced
against a server on another port, now it reads the environment with
the probe port as the default; the README and the Java metrics test
claimed no Object in the declared path while the snapshot series
entries are open tables, `List<Map<String, Object>>` and
`Record<string, unknown>[]`, because their label names are dynamic,
now stated as declared; the typed fixture tests defaulted to the
stale `Aither-typed-ext` clone path, now `../../Aither` or an
explicit argument; the Java metrics test did not configure or check
the `service=aithertest` label the JavaScript test checks, now both
do, and the JavaScript test checks the config port bounds like the
Java one; the agent loop, memory, and PostgreSQL tests printed PASS
without asserting their deterministic fake results, now they assert
them. Secret scan over every blob in the history found no
credentials, `extensions/` stays ignored and untracked, and the
installed metrics 0.2.0 is byte identical to the aither-extensions
main.

Ran and passed:
- Published 0.7.0 Java: compile, FakeTest, StreamingTest,
  EmbeddingTest, AgentLoopTest, and MemoryCompactionTest with the
  fake provider. Main with Ollama llama3.2:1b called get_weather
  and answered 18C. MultimodalTest with moondream described the
  scene. PostgresTest green with disposable pgvector pg16 on
  loopback under the new opt-in.
- Published 0.7.0 JavaScript: index, streaming, embedding, agent
  loop, and memory and compaction with the fake provider.
  ollama-tool-test with llama3.2:1b called get_weather and answered
  18C. multimodal-test with moondream described the scene.
  postgres-test green on the same pgvector, and pg-auth-probe
  reached the server through `AITHER_PG_PORT`. Against the
  published SDK the typed metrics test fails at import, no
  `generateExtensionTypes` export, which is why it stays candidate
  only until the next release.
- Spring on the published 0.7.0 starter: compile and execution
  with the embedded transport against Ollama llama3.2:1b,
  answering Hello.
- Candidate from Aither main 459a7a5, built in /tmp on the machine,
  Java installed in the local Maven repository as
  0.7.0-main-459a7a5 with the SDK suite green, 112 tests, and
  JavaScript pointing at the candidate clone with a local linux-x64
  prebuild and no published platform package in the path.
  MetricsTest and metrics-test.mjs called typed config, record,
  snapshot, and render with the label service=aithertest,
  recordedEvents=2, and render with aither_events_total, and the
  escape hatch, capability escape hatch, and generic invoke
  rejections named the declared function and the typed path.
  TypedFixturesTest and typed-fixtures-test.mjs green against the
  candidate fixtures. GenerateTypedExtensions regenerated the three
  Java interfaces byte identical to the committed ones, and
  metrics-test.mjs regenerated `javascript/generated/metrics.d.ts`
  identical to the committed one, so the generated types match the
  current metrics declaration with the short type names.

Pointers in this repository stay on the published 0.7.0 packages in
both SDKs and in the Spring app; the candidate pointers only ever
existed in the /tmp copy. The disposable PostgreSQL container was
removed at the end.

Did not run: installing the metrics extension by name through
aither-cli in this round, the already installed 0.2.0 was verified
identical to the aither-extensions main instead; the extension Lua
tests; any release or publication. The repository still has no
LICENSE file, which is an owner decision, not an audit fix.

### 2026-12-23, main d5b6f30 candidate and metrics 0.2.1

Pre-release validation of the frozen candidate: Aither main `d5b6f30`,
aither-cli main `68c4737`, aither-extensions main `7f571da` with metrics
0.2.1, and this repository at `47d9fc9`. Zero open pull requests in the
four repositories at the start. Candidate builds were local: Java
installed in the local Maven repository as `0.7.0-main-d5b6f30`,
JavaScript pointing at the candidate clone with a locally built native
addon and no published platform package. The candidate pointers only
existed in a `/tmp` copy of this repository. Ubuntu, JDK 21, Node 26
via nvm, Ollama with `llama3.2:1b` and `moondream`, disposable
PostgreSQL 16 with pgvector on loopback.

Finding, reproduced from a clean clone before any fix:
`scripts/test-all.sh` prepares Lua 5.5.1 and builds the native modules
against it, but never put that interpreter on `PATH`, so on a machine
whose system `lua` is 5.4.8 the Lua suite failed loading the native
modules with a version mismatch. Fixed in Aither PR #284
(`fix/test-all-lua-path`): `test-all.sh` exports the prepared Lua
directory at the front of `PATH` and `run-lua-tests.sh` prefers the
prepared interpreter when it exists. The battery below ran against
main `d5b6f30` plus that script fix. The pull request is open awaiting
owner review; nothing was merged in this round.

Ran and passed:
- Aither full Linux suite after the fix: native CTest 8/8, Lua suite,
  Python integration tests, Java SDK suite with 115 tests, Spring
  modules, Java quickstart, and both smoke tests.
- JavaScript SDK suite: typecheck and 101 tests.
- aither-cli built from main and `go test ./...` green. The metrics
  extension was installed by name through the CLI: release
  `metrics-v0.2.1`, SHA-256 verified, installed tree byte identical to
  the aither-extensions main. Manifest validation and the metrics Lua
  tests passed with 123 assertions.
- Java battery against the candidate: FakeTest, StreamingTest,
  EmbeddingTest, AgentLoopTest, and MemoryCompactionTest with the fake
  provider. PostgresTest green against the disposable pgvector server.
  Main with Ollama `llama3.2:1b` called `get_weather` for Springfield
  and answered 18C. MultimodalTest with moondream described the scene.
  MetricsTest called typed config, record, snapshot, and render
  against metrics 0.2.1 with the label `service=aithertest`,
  recordedEvents=2, seriesCount=11, overflow at 0, and the escape
  hatch, capability escape hatch, and generic invoke rejections naming
  the declared function and the typed path. TypedFixturesTest green,
  and GenerateTypedExtensions regenerated the three committed Java
  interfaces byte identical.
- JavaScript battery against the candidate: index, streaming,
  embedding, agent loop, and memory and compaction with the fake
  provider. postgres-test green on the same pgvector server, and
  pg-auth-probe reached the server through `AITHER_PG_PORT`.
  multimodal-test with moondream described the scene. metrics-test
  called typed config, record, snapshot, and render against metrics
  0.2.1, regenerated `javascript/generated/metrics.d.ts` identical to
  the committed file, and the argument, undeclared field, fractional
  integer, and escape hatch errors named function and field.
  typed-fixtures-test green. ollama-tool-test: the first run answered
  without calling the tool, a limitation of the 1b model, and the
  second run called `get_weather` for Springfield and answered 18C.
  Neither Ollama tool test asserts the call, so the record separates
  the model limitation from the runtime result.
- Spring app against the candidate starter and service client
  `0.7.0-main-d5b6f30`, embedded transport, Ollama `llama3.2:1b`,
  answering Hello.

Pointers restored to the published 0.7.0 packages in both SDKs and in
the Spring app, candidate `node_modules` and lockfile removed, compiled
java-candidate classes removed, and Java recompiled against the
published 0.7.0 as sanity. The disposable PostgreSQL container was
removed at the end. The metrics 0.2.1 install was also refreshed in
this repository checkout, where `extensions/` stays ignored.

Did not run: any release or publication, which stays an owner decision;
the macOS and Windows native builds, covered by CI and the release
pipeline; a clean-install smoke of the candidate packages, which only
exists once packages are published.
