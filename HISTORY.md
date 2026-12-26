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

### 2026-12-24, main d61e237 candidate for 0.9.0 and metrics 0.2.2

Pre-release validation of the 0.9.0 candidate tree: Aither main
`d61e237` (the 0.9.0 preparation is a version bump and docs over this
tree, code unchanged; Umbra stays stock Lua 5.5.1 pinned at
`7579fc9d7ed90240487251dfb69168f8e64e9294` until 1.0.0), aither-cli
main `eaddb3f`, and metrics 0.2.2 installed by name through the CLI
(release `metrics-v0.2.2`, SHA-256 verified). Candidate builds were
local: Java installed in the local Maven repository as
`0.9.0-main-d61e237`, JavaScript pointing at the candidate clone with
a locally built native addon and no published platform package. The
candidate pointers only existed in a `/tmp` copy of this repository.
Ubuntu, JDK 21, Node 26 via nvm, Ollama with `llama3.2:1b` and
`moondream`, disposable PostgreSQL 16 with pgvector on loopback.

Findings, all reproduced by execution:

- JavaScript SDK suite on Node 26: 107 of 108 tests pass.
  `chat AbortSignal during retry backoff stops before the next
  attempt` fails consistently (full suite plus three isolated
  reruns): the abort does not interrupt the 5 second retry backoff,
  so the call settles only after the backoff elapses. The same tree
  is green in CI on Node 22 and 24, so this is either Node 26
  specific or specific to the locally built addon; it is not a flake.
  The AitherTest JavaScript battery itself was fully green.
- `scripts/test-all.sh` stops in the service process integration
  tests on this machine: the system LuaRocks is a Lua 5.1 script, so
  `test_luarocks_tree_loads_extension` fails with `Failed finding Lua
  header files` when the prepared Lua 5.5.1 is on `PATH`. The test
  only skips when LuaRocks is absent, not when it targets another Lua
  version. The remaining test-all steps were run separately and
  passed (native TLS integration, benchmark hosts, Java packaging,
  quickstart, JNI and client smokes).
- The Maven plugin module declares JUnit Jupiter tests but pins no
  surefire version, so Maven runs surefire 2.17 and reports
  `Tests run: 0`: the two plugin unit tests never execute. The
  plugin itself was validated as a consumer below.
- Regenerating the typed Java interfaces with the candidate adds
  `EXTENSION_NAME` and `DECLARATION_FINGERPRINT` constants to all
  three committed interfaces; the regenerated files are kept in this
  repository. `javascript/generated/metrics.d.ts` regenerated
  identical.

Ran and passed:

- Aither native CTest 8/8 and the Lua suite through test-all up to
  the LuaRocks environment failure above; worker pool integration
  green; native TLS integration, benchmark host build, Java
  quickstart against the candidate, JNI smoke, and client smoke
  green when run separately.
- Java modules installed as the candidate: runtime suite 122 tests,
  Spring Boot starter, Spring AI, service client, and the Maven
  plugin module all build and install.
- aither-cli built from main, `go test ./...` green, metrics 0.2.2
  installed by name with SHA-256 verification, manifest check
  green, and the metrics Lua tests pass with 134 assertions.
- Java battery against the candidate: FakeTest, StreamingTest,
  EmbeddingTest, AgentLoopTest, and MemoryCompactionTest with the
  fake provider. PostgresTest green against the disposable pgvector
  server. Main with Ollama `llama3.2:1b` called `get_weather` for
  Springfield and answered 18C. MultimodalTest with moondream
  described the scene. MetricsTest called typed config, record,
  snapshot, and render against metrics 0.2.2 with the label
  `service=aithertest`, recordedEvents=2, seriesCount=11, overflow
  at 0, and the escape hatch, capability escape hatch, and generic
  invoke rejections naming the declared function and the typed path.
  TypedFixturesTest green.
- Annotation processor consumer project against the candidate:
  `@AitherExtensions("metrics")` generated `MetricsExtension` at
  compile time with extension name, version 0.2.2, manifest path,
  and declaration fingerprint; `loadExtension(Class)` plus typed
  config, record, snapshot, and render passed. Maven plugin
  consumer project against the candidate: the
  `generate-extension-interfaces` goal generated
  `DevAitherMetricsExtension` in generate-sources and the same typed
  load and config call passed. Neither consumer project is committed
  in this repository yet.
- JavaScript battery against the candidate: index, streaming,
  embedding, agent loop, and memory and compaction with the fake
  provider. postgres-test green on the same pgvector server, and
  pg-auth-probe reached the server through `AITHER_PG_PORT` (plain
  OK, TLS required correctly rejected by the non-TLS server).
  multimodal-test with moondream described the scene.
  ollama-tool-test called `get_weather` for Springfield and answered
  18C. metrics-test called typed config, record, snapshot, and
  render against metrics 0.2.2 and regenerated
  `javascript/generated/metrics.d.ts` identical to the committed
  file. typed-fixtures-test green.
- Spring app against the candidate starter and service client,
  embedded transport, Ollama `llama3.2:1b`, answering Hello.

Pointers restored to the published 0.8.0 packages in both SDKs and
in the Spring app (they still pointed at 0.7.0 before this round),
candidate `node_modules` and lockfile removed, compiled
java-candidate classes removed, and sanity checks run against the
published packages after deleting the locally overwritten 0.8.0
artifacts from the local Maven repository so Maven Central served
them: Java compile, FakeTest, and the typed MetricsTest green;
JavaScript install from npm with the published linux-x64 platform
package, index and metrics-test green; Spring compile green. The
disposable PostgreSQL container was removed at the end. The metrics
0.2.2 install was also refreshed in this repository checkout, where
`extensions/` stays ignored. The candidate
`0.9.0-main-d61e237` artifacts remain in the local Maven repository.

Did not run: any tag, release, publication, or merge, which stays an
owner decision; the macOS and Windows native builds, covered by CI
and the release pipeline; a clean-install smoke of the candidate
packages, which only exists once packages are published; moving
`MetricsTest` from `java-candidate/` into `java/src/main/java/`,
still pending cleanup now that the published SDK has the typed API.

### 2026-12-24, final main fd9f6b6 candidate for 0.9.0

Pre-release validation of the final 0.9.0 tree: Aither main `fd9f6b6`
(merge of the 0.9.0 preparation #300, no tag and no publication yet),
covering the delta since the `d61e237` round: Qdrant UUIDv5 point IDs
without luaossl (#302), the Gradle annotation processor path and
processor documentation (#304), typed persistence status and retry
results in the Java and JavaScript SDKs (#305), the pinned surefire in
the Maven plugin module, and the darwin tag commit fix in the manual
publish workflows (#315, workflow only, not exercised here). Candidate
builds were local from a fresh clone of main: Java installed in the
local Maven repository as `0.9.0-main-fd9f6b6`, JavaScript pointing at
the candidate clone with a locally built native addon and no published
platform package. The candidate pointers only existed in a `/tmp` copy
of this repository. Ubuntu, JDK 21, Node 26 via nvm, Ollama with
`llama3.2:1b` and `moondream`, disposable PostgreSQL 16 with pgvector
on loopback, metrics 0.2.2 already installed under `extensions/`.

Findings, all reproduced by execution, none fixed in this round:

- `npm ci` in `sdks/aither-js` fails with EUSAGE on this tree, also
  with `--ignore-scripts --omit=optional`, the exact form the JS CI
  typecheck job runs: the lockfile optionalDependencies now require
  the platform packages at 0.9.0, but the resolved lock entries still
  carry 0.8.0. `scripts/sync-version.py` rewrites the requirement and
  documents that the resolved entries only refresh after npm publish,
  with one lockfile regeneration commit after each release. Until
  that regeneration, a clean `npm ci` of the SDK does not work on
  main. The candidate was installed with
  `npm install --omit=optional --package-lock=false` instead, which
  leaves the committed lockfile untouched.
- `npm ci` in `examples/quickstart/javascript` succeeds but installs
  `@aither-runtime/sdk-js` 0.5.0: the lockfile claims version 0.9.0
  while `resolved` still points at the 0.5.0 tarball, so the
  quickstart silently runs an old published SDK. Same lockfile
  regeneration class as above, older and silent.
- `scripts/test-all.sh` still stops in the service process integration
  tests on this machine for the same environment reason as the
  previous round: the system LuaRocks targets Lua 5.1, so
  `test_luarocks_tree_loads_extension` fails with `Failed finding Lua
  header files`. The remaining test-all steps were run separately and
  passed.
- The JavaScript AbortSignal retry backoff test that failed on Node 26
  in the previous round passes now, in the full suite: 108 tests, 107
  pass, 1 skipped (the bundled platform addon load, skipped because
  no platform package is installed for the candidate).

Ran and passed:

- Aither native CTest 8/8 and the full Lua suite (46 test files)
  through test-all up to the LuaRocks environment failure above,
  including `qdrant_vector_store_test` with the known UUIDv5 vectors
  for the DNS namespace plus `doc-1` and plus 100 `a` bytes, checked
  independently against Python `uuid.uuid5`, and
  `package.loaded["openssl.digest"]` still nil after upsert. No
  `luaossl` reference remains in `src/`, `sdks/`, or `native/`; only
  the release notes mention dropping it. Worker pool integration
  green; native TLS integration, benchmark host build, Java
  quickstart against the candidate, JNI smoke, and client smoke green
  when run separately.
- Java modules installed as the candidate: runtime suite 123 tests,
  Spring Boot starter, Spring AI, and service client build and
  install. The Maven plugin module now runs its 2 unit tests under
  the pinned surefire instead of reporting `Tests run: 0`.
- JavaScript SDK `npm run test:all` against the locally built addon:
  typecheck green, 107 of 108 tests pass, 1 skipped as above.
- Java battery against the candidate: FakeTest, StreamingTest,
  EmbeddingTest, AgentLoopTest, and MemoryCompactionTest with the
  fake provider. PostgresTest green against the disposable pgvector
  server. Main with Ollama `llama3.2:1b` answered 18C for Springfield.
  MultimodalTest with moondream described the scene. MetricsTest typed
  config, record, snapshot, and render against metrics 0.2.2 with
  recordedEvents=2, seriesCount=11, overflow at 0, and the three
  escape hatch rejections. TypedFixturesTest green.
- Typed persistence as a consumer, new in this round:
  `java-candidate/PersistenceTypedTest.java` and
  `javascript/persistence-typed-test.mjs` configure the PostgreSQL
  vector and session stores with the outbox write policy and check
  `persistenceStatus` and `retryPersistence` (plain and forced) as
  typed values: both stores report pending=0, failed=0, lastError
  null or absent, and retry attempted, delivered, and remaining all
  zero after a delivered write. A direct store without the outbox
  policy reports no entry, which is the documented semantics.
- Annotation processor consumers against the candidate: the Gradle
  consumer project generated `MetricsExtension` at compile time with
  extension name `dev.aither.metrics`, version 0.2.2, and declaration
  fingerprint, and `loadExtension(Class)` plus typed config passed
  under `./gradlew clean run`. The Maven processor consumer generated
  the same interface and typed config passed. Neither consumer project
  is committed in this repository yet.
- JavaScript battery against the candidate: index, streaming,
  embedding, agent loop, and memory and compaction with the fake
  provider. postgres-test and persistence-typed-test green on the
  same pgvector server, pg-auth-probe plain OK and TLS correctly
  rejected by the non-TLS server. multimodal-test with moondream
  described the scene. ollama-tool-test answered 18C for Springfield.
  metrics-test typed config, record, snapshot, and render against
  metrics 0.2.2, regenerated `javascript/generated/metrics.d.ts`
  identical. typed-fixtures-test green.
- Spring app against the candidate starter and service client,
  embedded transport, Ollama `llama3.2:1b`, answering Hello.
- Web quickstart `npm ci` and `npm run check` green.

Pointers in this repository stayed on the published 0.8.0 packages in
both SDKs and in the Spring app; the candidate pointers only existed
in the `/tmp` copy, which was discarded with the disposable
PostgreSQL container. Sanity checks against the published packages in
this checkout: Java compile, FakeTest, and the typed MetricsTest
green; JavaScript install from npm at 0.8.0, index, metrics-test, and
persistence-typed-test green; Spring compile green. Candidate
`node_modules` and lockfile from the sanity install were removed.
The candidate `0.9.0-main-fd9f6b6` artifacts remain in the local Maven
repository, and the candidate clone remains at
`~/projects/Aither-candidate-090-final` on a clean `fd9f6b6`.

Did not run: any tag, release, publication, or merge, which stays an
owner decision; the macOS and Windows native builds, covered by CI
and the release pipeline; the manual publish workflows changed in
#315; a live Qdrant server, the Qdrant store was exercised through
its fake transport test with known UUIDv5 vectors; a clean-install
smoke of the candidate packages, which only exists once packages are
published; moving `MetricsTest` from `java-candidate/` into
`java/src/main/java/`, still pending cleanup.

### 2026-12-24, RAG delta candidate for 0.9.0

Validation of the RAG delta merged after the `fd9f6b6` round: Java
typed chunking and metadata filter parity (#333),
`openai_compatible` embeddings (#322), inclusive `min_score` with
store pushdown and the #323 decision keeping hybrid, sparse, rerank,
and query expansion out of the 1.0 contract (#326), embedding
migration hardening (#325), cancellation for embedding, retrieval,
indexing, deletion, and migration (#331), and the retrieval
evaluation protocol series 2 (#324). Candidate builds were local
from main `bfb8b48`: Java installed in the local Maven repository as
`0.9.0-main-bfb8b48`, JavaScript pointing at the candidate clone
with a locally built native addon and no published platform
package. The candidate pointers only existed in a `/tmp` copy of
this repository. Ubuntu, JDK 21, Node 26 via nvm, Ollama with
`llama3.2:1b`, `moondream`, and `nomic-embed-text:latest`,
disposable PostgreSQL 16 with pgvector on loopback, metrics 0.2.2
already installed under `extensions/`.

Finding, reproduced by execution and fixed in this round:

- JavaScript `retrieve` with a `min_score` above every score, a
  retrieve against an empty store, and `embedMany([])` returned
  `{}` instead of an empty array: an empty Lua table crosses the
  native boundary as an empty object, and the JavaScript SDK did
  not normalize it the way the Java SDK already does. Fixed in
  #334 with a unit test, merged, and the consumer test below passes
  against the merged main.

Ran and passed:

- Aither native CTest 8/8 and the full Lua suite through
  test-all up to the known LuaRocks
  environment failure (system LuaRocks targets Lua 5.1). The
  remaining test-all steps ran separately and passed: worker pool,
  native TLS, and service process integration except the same
  LuaRocks case, benchmark host build, Java quickstart, JNI smoke,
  and client smoke. The native TLS test needs the Lua 5.5.1
  interpreter first on `PATH`; with the system Lua it segfaults
  loading the 5.5 native module, on the previous candidate tree
  as well.
- Java modules installed as the candidate: runtime suite 129 tests,
  service client, Spring Boot starter, Spring AI, and Maven plugin
  (2 tests) build and install.
- JavaScript SDK `npm run test:all` against the locally built
  addon: typecheck green, 111 of 112 tests pass before the #334
  fix and 112 of 113 after it, 1 skipped (the bundled platform
  addon load, skipped because no platform package is installed for
  the candidate).
- Retrieval evaluation series 2: `--self-test` and
  `--validate-corpus` green offline, and the real-model run with
  `nomic-embed-text:latest` reproduced the recorded numbers in
  every configuration (recall@1 0.9688, 31/32; MRR 0.9844; minimum
  gate pass), with indexed counts 40, 64, and 119.
- New consumer tests for the delta, kept in this repository:
  `java-candidate/RagDeltaTest.java` and
  `javascript/rag-delta-test.mjs`. Both index chunked documents
  (6 chunks from 2 documents at `max_chars` 40, overlap 8), check
  chunk IDs and `aither_source_id` metadata, metadata filter
  equality, inclusive `min_score`/`minScore` at the boundary score
  and empty above the top score, stale chunk removal on reindex,
  `openai_compatible` embeddings against a local server that omits
  the response model and per-item index (configured model fallback,
  matching document ranked first, explicit failure on a configured
  dimension the server does not honor), and embedding migration on
  the disposable PostgreSQL: status groups 2 stale entries under
  the old model, reindex from the old 8-dimension table into a new
  16-dimension table migrates 2 and deletes 2 stale source copies,
  migrated entries stay searchable with metadata and filter, and
  an in-place rerun skips both as already matching. Java validates
  empty and malformed filters and invalid chunking locally;
  JavaScript rejects an unknown retrieve option. Cancellation:
  JavaScript `AbortSignal` interrupts in-flight embed and indexing
  against a delayed local server (2 requests, 2 disconnects);
  Java closing the Runtime from another thread cancels the
  in-flight embed in about 400 ms against a 5 s server delay.
- Java battery against the candidate: FakeTest, StreamingTest,
  EmbeddingTest, AgentLoopTest, and MemoryCompactionTest with the
  fake provider. PostgresTest and PersistenceTypedTest green
  against the disposable pgvector server. Main with Ollama
  `llama3.2:1b` answered 18C for Springfield on retry; the first
  run was a model-side tool-call failure, not a Runtime failure.
  MultimodalTest with moondream described the scene. MetricsTest
  typed config, record, snapshot, and render against metrics
  0.2.2 with recordedEvents=2 and seriesCount=11.
  TypedFixturesTest green.
- JavaScript battery against the candidate: index, streaming,
  embedding, agent loop, and memory and compaction with the fake
  provider. postgres-test and persistence-typed-test green on the
  same pgvector server, pg-auth-probe plain OK. multimodal-test
  with moondream described the scene. ollama-tool-test answered
  18C for Springfield. metrics-test typed against metrics 0.2.2.
  typed-fixtures-test green.
- Spring app against the candidate starter and service client,
  embedded transport, Ollama `llama3.2:1b`, answering Hello.

Pointers in this repository stayed on the published 0.8.0 packages
in both SDKs and in the Spring app; the candidate pointers only
existed in the `/tmp` copy, which was discarded with the disposable
PostgreSQL container. Sanity checks against the published packages
in this checkout: Java compile, FakeTest, and the typed MetricsTest
green; JavaScript install from npm at 0.8.0, index, metrics-test,
and persistence-typed-test green; Spring compile green. The
candidate `0.9.0-main-bfb8b48` artifacts remain in the local Maven
repository, and the candidate clone remains at
`~/projects/Aither-candidate-rag-delta` on main `a9b1259` after the
#334 merge, with the JavaScript RAG delta test revalidated there.

Did not run: any tag, release, or publication, which stays an
owner decision; the macOS and Windows native builds, covered by
CI and the release pipeline; a live Qdrant server, the Qdrant
store was exercised through its fake transport tests in the Lua
suite; a clean-install smoke of the candidate packages, which
only exists once packages are published; moving `MetricsTest`
from `java-candidate/` into `java/src/main/java/`, still pending
cleanup.

### 2026-12-25, 0.9.0 caveat delta candidate

Validation of the caveat delta merged after the RAG round: migration
tombstones (#336), retrieval corpus v2 (#337), sliced worker backoff
and late-result discard on cancellation (#338), and the lockfile
guard with declared pending mismatches (#339). Candidate builds were
local from main `c9c406d`: Java installed in the local Maven
repository as `0.9.0-main-c9c406d`, JavaScript pointing at the
candidate clone with a locally built native addon. The candidate
pointers only existed in a `/tmp` copy of this repository. Ubuntu,
JDK 21, Node 26 via nvm, Ollama with `llama3.2:1b`, `moondream`,
and `nomic-embed-text:latest`, disposable PostgreSQL 16 with
pgvector on loopback, metrics 0.2.2 under `extensions/`.

Ran and passed:

- RAG delta in both SDKs, extended in this round: deleting `mig-b`
  in the migration target before reindexing records a tombstone, the
  migration scans 2, reindexes 1 and reports
  `skipped_tombstoned=1` in JavaScript and
  `skippedTombstoned=1` in Java, the deleted document stays absent,
  and an explicit index clears the tombstone. Chunking, filter,
  inclusive `min_score`, `openai_compatible` embeddings and
  cancellation by AbortSignal and by closing the Runtime stayed
  green.
- Java battery against the candidate: FakeTest, StreamingTest,
  EmbeddingTest, AgentLoopTest, MemoryCompactionTest, PostgresTest,
  Main and MultimodalTest against real Ollama models, plus
  MetricsTest, PersistenceTypedTest, TypedFixturesTest and
  RagDeltaTest from java-candidate.
- JavaScript battery against the candidate: index, streaming,
  embedding, agent loop, memory compaction, postgres,
  persistence-typed, metrics, typed-fixtures, rag-delta,
  ollama-tool and multimodal, all green.
- Spring app against the candidate starter and service client,
  embedded transport, Ollama `llama3.2:1b`, answering Hi.
- Lockfile guard on the candidate tree: check-lockfiles passes with
  the 6 declared pending mismatches printed as warnings, strict
  mode fails before npm publish as designed, and the regeneration
  script dry run prints the post-publish plan without changes.
- Corpus v2 numbers were not re-measured in this round; the
  recorded run from #337 stands, with overlapping intervals and no
  general chunking claim.

Pointers in this repository stayed on the published 0.8.0 packages;
sanity checks against them after validation: Java compile and
FakeTest green, JavaScript install from npm at 0.8.0 with index and
metrics-test green. The candidate `0.9.0-main-c9c406d` artifacts
remain in the local Maven repository and the candidate clone
remains at `~/projects/Aither-candidate-rag-delta` on main
`c9c406d`.

Did not run: any tag, release, or publication, which stays an owner
decision; macOS and Windows native builds, covered by CI; a live
Qdrant server; a clean-install smoke of the candidate packages,
which only exists once packages are published.

### 2026-12-25, 0.9.0 tombstone pruning candidate

Validation of the delta merged after the caveat round: automated
post-publish lockfiles (#340), second embedding model and Qdrant
exact search in the retrieval corpus (#341), and tombstone pruning
(#342). Candidate builds were local from main `ab2571d`: Java
installed in the local Maven repository as `0.9.0-main-ab2571d`,
JavaScript pointing at the candidate clone with a locally built
native addon and no published platform package. The candidate
pointers only existed in a `/tmp` copy of this repository. Ubuntu,
JDK 21, Node 26 via nvm, disposable PostgreSQL 16 with pgvector and
Qdrant 1.20.3 on loopback, metrics 0.2.2 under `extensions/`.

Ran and passed:

- RAG delta in both SDKs, extended in this round: after the
  explicit index clears the tombstone, deleting `mig-b` again
  reports `tombstones=1` in the embedding index status, a prune
  inside the retention window removes 0 and the source rerun still
  reports `skipped_tombstoned=1` / `skippedTombstoned=1`, a
  zero-retention prune removes 1, status returns to
  `tombstones=0`, and the next rerun migrates the ID again.
  Chunking, filter, inclusive `min_score`, `openai_compatible`
  embeddings and cancellation stayed green.
- Qdrant consumer check against the live server with
  `exact_search = true`: exact hits, two tombstones counted after
  deletes, prune inside the window removes 0, zero-retention prune
  removes 2, status back to zero.
- Lockfile automation on the candidate tree: check-lockfiles
  passes with the 6 declared pending mismatches, and the
  regeneration dry run prints the post-publish plan (registry
  missing for every 0.9.0 package, lockfile regeneration, pending
  declarations cleared, strict guard) without changes. Corpus
  numbers were not re-measured; the recorded #341 run stands.
- Candidate sanity: Java FakeTest, JavaScript index and typed
  metrics-test against metrics 0.2.2.

Pointers in this repository stayed on the published 0.8.0 packages;
sanity checks against them after validation: Java compile and
FakeTest green, JavaScript index green. The candidate
`0.9.0-main-ab2571d` artifacts remain in the local Maven repository
and the candidate clone remains at
`~/projects/Aither-candidate-rag-delta` on main `ab2571d`.

Did not run: any tag, release, or publication, which stays an owner
decision; macOS and Windows native builds, covered by CI; a
clean-install smoke of the candidate packages, which only exists
once packages are published; the full Ollama and Spring battery,
unchanged by this delta and covered in the previous rounds.

### 2026-12-25, 0.9.0 tombstone prune hardening candidate

Validation of the delta merged after the tombstone pruning round:
conditional Qdrant prune and tombstone indexes (#344), on merged
main `daf6cbb`. Candidate builds were local: Java installed in the
local Maven repository as `0.9.0-main-daf6cbb`, JavaScript pointing
at the candidate clone with a locally built native addon. Candidate
pointers only existed in `/tmp` copies of this repository.
Disposable PostgreSQL 16 with pgvector and Qdrant 1.20.3 on
loopback.

Ran and passed:

- Lua store tests on the candidate: Qdrant, PostgreSQL and
  embedding migration suites.
- Live persistence integration against both disposable stores with
  `AITHER_REQUIRE_LIVE_INTEGRATION=1`: PostgreSQL VectorStore and
  SessionStore, Qdrant VectorStore and Qdrant exact search.
- JavaScript `rag-delta-test` and Java `RagDeltaTest` against the
  candidate, including tombstone prune inside and past the
  retention window, chunking, filter, inclusive `min_score`,
  `openai_compatible` embeddings and cancellation.

Pointers in this repository stayed on the published 0.8.0 packages.
The candidate `0.9.0-main-daf6cbb` artifacts remain in the local
Maven repository and the candidate clone remains at
`~/projects/Aither-candidate-rag-delta` on main `daf6cbb`.

Did not run: any tag, release, or publication, which stays an owner
decision; macOS and Windows native builds, covered by CI; a
clean-install smoke of the candidate packages, which only exists
once packages are published; the full Ollama and Spring battery,
unchanged by this delta and covered in the previous rounds.

### 2026-12-26, 0.9.0 final delta candidate

Validation of the delta merged after the tombstone prune hardening
round: SDK explicit options and connection errors (#355), chat and
provider contracts (#359), runtime guards (#360), extension
processor, declaration, and loader contract (#361), and the lockfile
script executable bit (#362). Candidate builds were local from main
`38e8a72`: Java installed in the local Maven repository as
`0.9.0-main-38e8a72`, JavaScript pointing at the candidate clone
with a locally built native addon and no published platform package.
The candidate pointers only existed in a `/tmp` copy of this
repository. Ubuntu, JDK 21, Node 26 via nvm, Ollama with
`llama3.2:1b` and `moondream:latest`, metrics 0.2.2 under
`extensions/`.

Ran and passed:

- New final delta consumer tests in both SDKs
  (`javascript/final-delta-test.mjs`,
  `java-candidate/FinalDeltaTest.java`): unknown host and Aitheron
  configuration keys reject naming the key, native adapter options
  combined with a supplied adapter reject, agent policy keys inside
  `chatOptions` reject, retrieve without `limit` rejects, audio/ogg
  content parts reject, a throwing `onEvent` observer is isolated
  with `step_started` delivered first, exact-fit Aitheron creation
  at the resident cap succeeds, and a provider connection failure
  names the configured host and the next step in both SDKs.
- Extension contract on the candidate: typed MetricsTest and
  metrics-test, typed fixtures in both SDKs, JavaScript declaration
  validation rejecting an array without `items`, a Java compile
  with `@AitherExtensions` on an invalid declaration failing in the
  annotation processor with the loader reason, and a failing
  extension load reporting FAILED, rolling back its registration,
  and loading on retry after the cause is fixed.
- JavaScript battery against the candidate: index, streaming,
  embedding, agent loop, memory compaction, metrics, typed
  fixtures, rag-delta, final-delta, ollama-tool and multimodal
  against real Ollama models, all green. The rag-delta migration
  section printed SKIP without the PostgreSQL opt-in.
- Java battery against the candidate: FakeTest, StreamingTest,
  EmbeddingTest, AgentLoopTest, MemoryCompactionTest, Main and
  MultimodalTest against real Ollama models, plus MetricsTest,
  TypedFixturesTest, RagDeltaTest and FinalDeltaTest from
  java-candidate, all green.
- Candidate tree checks: `scripts/check-lockfiles.py` executed
  directly through its shebang, passing with the 4 declared pending
  platform mismatches; the Lua test suites, native worker-pool and
  native TLS integration tests, benchmark host build, and the Java
  reactor install with its tests (140 runtime tests) green.

Pointers in this repository stayed on the published 0.8.0 packages;
sanity checks against them after validation: Java compile and
FakeTest green, JavaScript install from npm at 0.8.0 with index
green. The candidate `0.9.0-main-38e8a72` artifacts remain in the
local Maven repository and the candidate clone remains at
`~/projects/Aither-candidate-rag-delta` on main `38e8a72`, clean.

Did not run: any tag, release, or publication, which stays an owner
decision; macOS and Windows native builds, covered by CI; a
clean-install smoke of the candidate packages, which only exists
once packages are published; the PostgreSQL and Qdrant live
sections, unchanged by this delta and covered in the previous
rounds; the LuaRocks tree service-process test on this machine,
where the apt LuaRocks 3.8 cannot configure a Lua 5.5 tree, covered
by CI on the same tree.

### 2026-12-26, 0.9.0 performance and adoption delta candidate

Validation of the delta merged after the final delta round:
performance slices (#373, native pool headroom, sliced cancellation
waits, shared array metatable, empty options omitted, deterministic
perf budgets) and the no-key fake-provider quickstart (#374), on
merged main `c73c6a7`. Candidate builds were local: native and
Node-API addon rebuilt in the candidate clone, Java installed in the
local Maven repository as `0.9.0-main-c73c6a7`, JavaScript pointing
at the candidate clone with no published platform package. The
candidate pointers only existed in a `/tmp` copy of this repository.
Ubuntu, JDK 21, Node 26 via nvm, Ollama with `llama3.2:1b`.

Ran and passed:

- Candidate tree gates for the delta:
  `tests/runtime/lua/runtime/perf_budget_test.lua` green
  (`wait_keys=37`, retained Lua heap 1451.0 B per seeded resident
  against the 1500 B budget), which asserts the native pool holds
  twice `max_in_flight` and every marked array shares one
  metatable; the native worker-pool integration test green with the
  prepared Lua 5.5.1 interpreter on PATH.
- New consumer delta tests in both SDKs
  (`javascript/perf-adoption-delta-test.mjs`,
  `java-candidate/PerfAdoptionDeltaTest.java`): 30 sequential plus
  20 parallel fake-provider turns under a small concurrency bound
  with no transport `QUEUE_FULL`, and usage snapshot arrays staying
  arrays and lists across the boundary.
- No-key quickstart against the candidate in both languages: Java
  quickstart tests (3) green with
  `-Daither.version=0.9.0-main-c73c6a7` and `Hello` printing
  `It is 18°C in Springfield.`; JavaScript `npm run check` green
  (7 tests) against the local SDK and `npm run hello` printing the
  same line. No API key and no Ollama involved in either.
- JavaScript battery against the candidate: index, streaming,
  embedding, agent loop, memory compaction, perf-adoption-delta,
  final-delta and ollama-tool against real Ollama `llama3.2:1b`,
  all green.
- Java battery against the candidate: FakeTest, StreamingTest,
  EmbeddingTest, AgentLoopTest, MemoryCompactionTest and Main
  against real Ollama `llama3.2:1b`, plus PerfAdoptionDeltaTest and
  FinalDeltaTest from java-candidate, all green. Two test sources
  were stale against the frozen Java API from #368 and were fixed:
  `FinalDeltaTest` now compares the `AgentEvent.Type` enum, and
  `StreamingTest` needed the `ChatStreamEvent.Type.DELTA` enum
  comparison in the candidate copy only, because `java/` still
  compiles against the published 0.8.0 where `type()` is a string;
  it moves with the 0.9.0 publish.
- The workflow residue from #374 closed in Aither PR #375: CI runs
  the JavaScript quickstart `npm run check` against the local SDK
  on one Node 22 Linux leg, mirroring the Java quickstart step.
  Full CI green (44 pass, 6 skipping, docker-service pass), the new
  step itself success in the js test job, merged as `413987d`. The
  0.9.0 release notes gained the performance and adoption
  highlights and state that this delta adds no breaking change.

Pointers in this repository stayed on the published 0.8.0 packages;
sanity checks against them after validation: Java compile and
FakeTest green, JavaScript index green on the installed 0.8.0
package. The candidate `0.9.0-main-c73c6a7` artifacts remain in the
local Maven repository and the candidate clone remains at
`~/projects/Aither-candidate-rag-delta`.

Did not run: any tag, release, or publication, which stays an owner
decision; macOS and Windows native builds, covered by CI; a
clean-install smoke of the candidate packages, which only exists
once packages are published; the PostgreSQL, Qdrant, multimodal,
metrics and Spring sections, unchanged by this delta and covered in
the previous rounds; a clean-machine timing benchmark, since the
delta gates counted quantities instead of timing samples.
