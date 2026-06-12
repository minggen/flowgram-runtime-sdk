# FlowGram Monolith Store-First Runtime Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Finish the monolith-first FlowGram runtime design: P0 safety, store-first runtime state, bridge/starter integration, and Redis-compatible extension points.

**Architecture:** Keep `flowgram-runtime-core` independent from Spring and bridge. Add public store/cancellation/timeout abstractions to core, route task and trace state through memory store by default, then expose host integration through bridge and a new Spring Boot starter module. Redis support is introduced as a compatible store implementation path without changing editor/runtime APIs.

**Tech Stack:** Java 8, Maven multi-module project, JUnit 5, AssertJ, Apache HttpClient 4.x, MagicScript, optional Spring Boot starter module.

---

## File Structure

Core runtime and safety:

- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/expression/ExpressionService.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/expression/ScriptExecutionOptions.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/expression/ScriptExecutionGuard.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/node/builtin/CodeNodeExecutor.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/node/builtin/HttpScriptProcessor.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowExecutionEngine.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/node/ExecutionContext.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/CancellationToken.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowExecutionOptions.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/ParallelMergeStrategy.java`

Store-first runtime:

- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/FlowgramStore.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/TaskStore.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/TraceStore.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/CancellationStore.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/LeaseStore.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/MemoryFlowgramStore.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/RuntimeTaskRecord.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowTaskManager.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowRuntime.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/observability/ExecutionTrace.java`

Bridge integration:

- Modify: `flowgram-runtime-bridge/src/main/java/wang/minggen/flowgram/runtime/bridge/CanvasRepository.java`
- Modify: `flowgram-runtime-bridge/src/main/java/wang/minggen/flowgram/runtime/bridge/InMemoryCanvasRepository.java`
- Create: `flowgram-runtime-bridge/src/main/java/wang/minggen/flowgram/runtime/bridge/CanvasQuery.java`
- Create: `flowgram-runtime-bridge/src/main/java/wang/minggen/flowgram/runtime/bridge/CanvasVersion.java`
- Modify: `flowgram-runtime-bridge/src/main/java/wang/minggen/flowgram/runtime/bridge/BridgeCanvas.java`
- Modify: `flowgram-runtime-bridge/src/main/java/wang/minggen/flowgram/runtime/bridge/FlowRuntimeBridge.java`
- Modify: `flowgram-runtime-bridge/src/main/java/wang/minggen/flowgram/runtime/bridge/ComponentDefinition.java`

Spring Boot starter:

- Modify: `pom.xml`
- Create: `flowgram-runtime-spring-boot-starter/pom.xml`
- Create: `flowgram-runtime-spring-boot-starter/src/main/java/wang/minggen/flowgram/runtime/starter/FlowgramRuntimeProperties.java`
- Create: `flowgram-runtime-spring-boot-starter/src/main/java/wang/minggen/flowgram/runtime/starter/FlowgramRuntimeAutoConfiguration.java`
- Create: `flowgram-runtime-spring-boot-starter/src/main/java/wang/minggen/flowgram/runtime/starter/FlowgramRuntimeController.java`
- Create: `flowgram-runtime-spring-boot-starter/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`

Redis-compatible store:

- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/redis/RedisFlowgramStore.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/redis/RedisStoreClient.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/redis/InMemoryRedisStoreClient.java`

Tests:

- Modify: `flowgram-runtime-core/src/test/java/wang/minggen/flowgram/runtime/expression/ExpressionServiceTest.java`
- Create: `flowgram-runtime-core/src/test/java/wang/minggen/flowgram/runtime/api/WorkflowRuntimeCancellationTest.java`
- Create: `flowgram-runtime-core/src/test/java/wang/minggen/flowgram/runtime/api/WorkflowRuntimeParallelMergeTest.java`
- Create: `flowgram-runtime-core/src/test/java/wang/minggen/flowgram/runtime/api/store/MemoryFlowgramStoreTest.java`
- Create: `flowgram-runtime-core/src/test/java/wang/minggen/flowgram/runtime/api/store/RedisFlowgramStoreTest.java`
- Modify: `flowgram-runtime-bridge/src/test/java/wang/minggen/flowgram/runtime/bridge/FlowRuntimeBridgeServiceTest.java`
- Modify: `flowgram-runtime-bridge/src/test/java/wang/minggen/flowgram/runtime/bridge/ComponentRegistryTest.java`
- Create: `flowgram-runtime-spring-boot-starter/src/test/java/wang/minggen/flowgram/runtime/starter/FlowgramRuntimeAutoConfigurationTest.java`

---

### Task 1: Script Execution Timeout and Guard

**Files:**
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/expression/ScriptExecutionOptions.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/expression/ScriptExecutionGuard.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/expression/ExpressionService.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/node/builtin/CodeNodeExecutor.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/node/builtin/HttpScriptProcessor.java`
- Test: `flowgram-runtime-core/src/test/java/wang/minggen/flowgram/runtime/expression/ExpressionServiceTest.java`

- [x] **Step 1: Write failing timeout and forbidden script tests**

Add tests that call `new ExpressionService(16, ScriptExecutionOptions.builder().timeoutMs(50).build())` and evaluate `while (true) {}` expecting a timeout message. Add a second test evaluating `import java.lang.System; return System.getenv();` expecting rejection before execution.

- [x] **Step 2: Run red test**

Run: `/bin/sh /Users/wang/Applications/IntelliJ\ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn -pl flowgram-runtime-core -Dflowgram.editor.build.skip=true -Dtest=ExpressionServiceTest test`

Expected: FAIL because the overload/options/guard do not exist.

- [x] **Step 3: Implement minimal guard**

Create `ScriptExecutionOptions` with `timeoutMs`, `allowImports`, and `forbiddenTokens`. Create `ScriptExecutionGuard` to reject dangerous tokens (`import`, `System.`, `Runtime.`, `ProcessBuilder`, `java.io`, `java.net`, `Class.forName`, `getClass`) and run evaluation in a single-thread executor with timeout.

- [x] **Step 4: Wire ExpressionService and node executors**

Add `ExpressionService(int cacheSize, ScriptExecutionOptions options)` and use the guard for `evaluate`. Keep existing constructor delegating to safe defaults. `CodeNodeExecutor` and `HttpScriptProcessor` keep using the service from context, so no broad API break is needed.

- [x] **Step 5: Run green test and full core tests**

Run the focused test, then run: `/bin/sh /Users/wang/Applications/IntelliJ\ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn -pl flowgram-runtime-core -Dflowgram.editor.build.skip=true test`

- [x] **Step 6: Commit**

Commit: `fix: guard script execution`

---

### Task 2: Cancellation Token and Node Timeout

**Files:**
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/CancellationToken.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowExecutionOptions.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/node/ExecutionContext.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowRuntime.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowExecutionEngine.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowTaskManager.java`
- Test: `flowgram-runtime-core/src/test/java/wang/minggen/flowgram/runtime/api/WorkflowRuntimeCancellationTest.java`

- [ ] **Step 1: Write failing cancellation test**

Create a blocking custom executor that checks `context.getCancellationToken().isCancellationRequested()` in a loop. Start a workflow, call `runtime.cancel(taskId)`, and assert the task terminates with cancellation.

- [ ] **Step 2: Write failing node timeout test**

Create a blocking custom executor that sleeps longer than `defaultNodeTimeoutMs`; assert `awaitResult` fails with a node timeout error.

- [ ] **Step 3: Run red tests**

Run: `/bin/sh /Users/wang/Applications/IntelliJ\ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn -pl flowgram-runtime-core -Dflowgram.editor.build.skip=true -Dtest=WorkflowRuntimeCancellationTest test`

- [ ] **Step 4: Implement token and timeout**

Add `CancellationToken` backed by task manager/store state. Add `WorkflowExecutionOptions` with `defaultNodeTimeoutMs`. Pass token and options into `ExecutionContext`. In `WorkflowExecutionEngine`, check cancellation before each node and execute node calls through a bounded future when timeout is configured.

- [ ] **Step 5: Run focused and full tests**

Run focused test and full core test.

- [ ] **Step 6: Commit**

Commit: `fix: add runtime cancellation and node timeout checks`

---

### Task 3: Parallel Branch State Isolation and Merge Strategy

**Files:**
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/ParallelMergeStrategy.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/domain/state/WorkflowState.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowExecutionEngine.java`
- Test: `flowgram-runtime-core/src/test/java/wang/minggen/flowgram/runtime/api/WorkflowRuntimeParallelMergeTest.java`

- [ ] **Step 1: Write failing conflict test**

Build a workflow where start branches to two assign nodes that both output `value` with different contents. Assert default merge strategy fails with conflict.

- [ ] **Step 2: Write failing collect-all test**

Configure runtime builder with `ParallelMergeStrategy.COLLECT_ALL`; assert output contains both branch results under a collection key.

- [ ] **Step 3: Run red tests**

Run focused test.

- [ ] **Step 4: Implement state copy and merge**

Add `WorkflowState.copy()` or equivalent. Fork one state per branch. Add merge logic for `ERROR_ON_CONFLICT`, `LAST_WINS`, and `COLLECT_ALL`. Cancel remaining branch futures if one branch fails.

- [ ] **Step 5: Run focused and full tests**

Run focused and full core tests.

- [ ] **Step 6: Commit**

Commit: `fix: isolate parallel branch state`

---

### Task 4: Public FlowgramStore and MemoryFlowgramStore

**Files:**
- Create store interfaces and records under `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/`
- Modify: `WorkflowTaskManager.java`
- Modify: `WorkflowRuntime.java`
- Test: `MemoryFlowgramStoreTest.java`

- [ ] **Step 1: Write failing memory store lifecycle tests**

Assert memory store can create task, update running/succeeded/failed status, append logs/events, query since sequence, update canvas state version, set cancellation, acquire/release lease.

- [ ] **Step 2: Run red test**

Run `MemoryFlowgramStoreTest`.

- [ ] **Step 3: Implement store interfaces and memory implementation**

Expose `FlowgramStore extends TaskStore, TraceStore, CancellationStore, LeaseStore`. Use existing `InMemoryRuntimeStore` internally. Keep Java 8 compatible POJOs.

- [ ] **Step 4: Wire WorkflowRuntime builder**

Add `WorkflowRuntime.Builder.store(FlowgramStore store)`. Default to `MemoryFlowgramStore`. Keep old APIs compatible.

- [ ] **Step 5: Run focused and full core tests**

- [ ] **Step 6: Commit**

Commit: `feat: add store-first runtime memory store`

---

### Task 5: Store-Backed Reports, Logs, Events, Canvas State, and Cancel

**Files:**
- Modify: `ExecutionTrace.java`
- Modify: `WorkflowTaskManager.java`
- Modify: `WorkflowRuntime.java`
- Test: existing runtime observability tests plus new store-backed tests.

- [ ] **Step 1: Write failing store-backed query test**

Run a workflow, query `runtime.logs`, `runtime.events`, `runtime.canvasState`, and assert the configured store also contains the same data.

- [ ] **Step 2: Write failing cross-runtime query test**

Use two `WorkflowRuntime` instances sharing one `MemoryFlowgramStore`; run task in runtime A and query report/logs/events through runtime B.

- [ ] **Step 3: Run red tests**

- [ ] **Step 4: Mirror trace writes into TraceStore**

Add trace sink support or let `WorkflowTaskManager` persist trace snapshots on access. Prefer append on event creation so store is the source of queryable state.

- [ ] **Step 5: Store-backed cancel**

`cancel(taskId)` writes store cancellation flag and cancels local future when present. Runtime execution checks store-backed token.

- [ ] **Step 6: Run focused and full core tests**

- [ ] **Step 7: Commit**

Commit: `feat: back runtime queries with flowgram store`

---

### Task 6: Bridge Canvas Repository and Component Definition Expansion

**Files:**
- Modify bridge classes listed above.
- Test bridge test suite.

- [ ] **Step 1: Write failing canvas repository tests**

Assert `InMemoryCanvasRepository` supports `list`, `delete`, `history`, and `loadVersion`.

- [ ] **Step 2: Write failing bridge lifecycle test**

Assert `FlowRuntimeBridge.shutdown()` closes runtime and `runCanvas` throws `FlowRuntimeException`/bridge business error when canvas is missing.

- [ ] **Step 3: Write failing component shape test**

Assert `ComponentDefinition` can carry frontend/runtime/ports/permission maps without losing old fields.

- [ ] **Step 4: Implement bridge extensions**

Add default methods to keep compatibility, implement in memory repository, expand component definition with optional maps.

- [ ] **Step 5: Run bridge tests**

Run: `/bin/sh /Users/wang/Applications/IntelliJ\ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn -pl flowgram-runtime-bridge -Dflowgram.editor.build.skip=true test`

- [ ] **Step 6: Commit**

Commit: `feat: expand bridge storage and component contracts`

---

### Task 7: Spring Boot Starter Module

**Files:**
- Add starter module and tests.

- [ ] **Step 1: Add Maven module and dependencies**

Add `flowgram-runtime-spring-boot-starter` to root `pom.xml`. Use Spring Boot autoconfigure/test dependencies with versions managed in root dependency management.

- [ ] **Step 2: Write failing auto-configuration tests**

Use `ApplicationContextRunner` to assert default beans: `FlowgramStore`, `CanvasRepository`, `ComponentRegistry`, `WorkflowRuntime`, `FlowRuntimeBridge`.

- [ ] **Step 3: Implement auto-configuration**

Add `FlowgramRuntimeAutoConfiguration`, properties, runtime controller, and autoconfigure imports.

- [ ] **Step 4: Write controller smoke tests**

Assert components endpoint and task run/report endpoint work with memory store.

- [ ] **Step 5: Run starter tests and full Maven tests**

- [ ] **Step 6: Commit**

Commit: `feat: add spring boot runtime starter`

---

### Task 8: Redis-Compatible Store Implementation

**Files:**
- Add Redis-compatible store under `api/store/redis`.
- Test with in-memory Redis client shim.

- [ ] **Step 1: Write failing Redis store compatibility tests**

Assert two `RedisFlowgramStore` instances sharing one `InMemoryRedisStoreClient` can query the same task/log/cancel/lease state.

- [ ] **Step 2: Implement RedisStoreClient abstraction**

Keep no external Redis dependency in core. Define minimal operations: `get`, `set`, `delete`, `incr`, `expire`, `rpush`, `lrange`, `setIfAbsent`.

- [ ] **Step 3: Implement RedisFlowgramStore**

Use Redis-like key conventions from the design document.

- [ ] **Step 4: Run Redis store tests and full core tests**

- [ ] **Step 5: Commit**

Commit: `feat: add redis-compatible flowgram store`

---

### Task 9: Final Verification

**Files:**
- All changed files.

- [ ] **Step 1: Run core tests**

`/bin/sh /Users/wang/Applications/IntelliJ\ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn -pl flowgram-runtime-core -Dflowgram.editor.build.skip=true test`

- [ ] **Step 2: Run bridge tests**

`/bin/sh /Users/wang/Applications/IntelliJ\ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn -pl flowgram-runtime-bridge -Dflowgram.editor.build.skip=true test`

- [ ] **Step 3: Run full Maven tests**

`/bin/sh /Users/wang/Applications/IntelliJ\ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn -Dflowgram.editor.build.skip=true test`

- [ ] **Step 4: Check git status**

Confirm only intentional files are changed; do not stage unrelated `flowgram-runtime-core/src/test/resources/` if it remains unrelated.

- [ ] **Step 5: Commit final verification/doc updates if needed**

Commit message depends on remaining changes.
