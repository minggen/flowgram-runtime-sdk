# Runtime Store Cache Internalization Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Simplify runtime storage so external callers configure a cache-style store with `WorkflowRuntime.builder().store(new MemoryRuntimeStore()).build()`, while task, trace, cancellation, and lease semantics remain internal to the runtime.

**Architecture:** Replace the public business-level `FlowgramStore` API with a low-level `RuntimeStore` cache SPI. Add an internal `WorkflowStateStore` adapter that owns task/log/event/canvas/cancellation/lease key conventions and uses the cache SPI. Keep only `MemoryRuntimeStore` as the concrete implementation in this change; Redis and DB stores remain future extensions.

**Tech Stack:** Java 8, JUnit 5, AssertJ, Maven multi-module project.

---

### Task 1: Lock the New Public Store API

**Files:**
- Modify: `flowgram-runtime-core/src/test/java/wang/minggen/flowgram/runtime/api/WorkflowRuntimeStoreBackedTest.java`
- Create: `flowgram-runtime-core/src/test/java/wang/minggen/flowgram/runtime/store/MemoryRuntimeStoreTest.java`
- Modify: `flowgram-runtime-spring-boot-starter/src/test/java/wang/minggen/flowgram/runtime/starter/FlowgramRuntimeAutoConfigurationTest.java`

- [x] **Step 1: Write failing tests**

Add tests proving callers pass `new MemoryRuntimeStore()` to the runtime builder, runtime state is queryable through another runtime sharing the same store, cancellation is shared through the same low-level store, and Spring auto-configuration exposes `RuntimeStore` rather than business-level store beans.

- [x] **Step 2: Run tests and verify red**

Run:

```bash
mvn -pl flowgram-runtime-core,flowgram-runtime-spring-boot-starter -am -Dflowgram.editor.build.skip=true test
```

Expected: compilation fails because `MemoryRuntimeStore` does not exist and `WorkflowRuntime.Builder.store(...)` still expects `FlowgramStore`.

### Task 2: Add Cache-Style Store Implementation

**Files:**
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/store/RuntimeStore.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/store/MemoryRuntimeStore.java`

- [x] **Step 1: Define `RuntimeStore` as a string-key cache SPI**

The interface exposes `put/get/remove`, `setIfAbsent`, `compareAndDelete`, `append/range`, and `clearPrefix/clear`.

- [x] **Step 2: Implement `MemoryRuntimeStore`**

Use concurrent maps for value keys and list keys. Support TTL for value keys and deterministic range slicing for appended values.

- [x] **Step 3: Run store tests**

Run:

```bash
mvn -pl flowgram-runtime-core -Dflowgram.editor.build.skip=true -Dtest=MemoryRuntimeStoreTest test
```

Expected: new store tests pass.

### Task 3: Move Business Storage Semantics Inside Runtime

**Files:**
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowStateStore.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/FlowgramTaskRecord.java`
- Create: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/FlowgramTaskStatus.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowRuntime.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/WorkflowTaskManager.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/CancellationToken.java`
- Modify: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/observability/ExecutionTrace.java`

- [x] **Step 1: Add internal `WorkflowStateStore`**

This adapter keeps key prefixes and typed conversions for tasks, logs, events, canvas state, cancellation, and leases.

- [x] **Step 2: Wire runtime through `RuntimeStore`**

`WorkflowRuntime.Builder.store(...)` accepts `RuntimeStore`, defaults to `new MemoryRuntimeStore()`, and internally creates `WorkflowStateStore`.

- [x] **Step 3: Update cancellation and trace writing**

`CancellationToken` reads/writes cancellation through `WorkflowStateStore`; `ExecutionTrace` appends logs/events/canvas through `WorkflowStateStore`.

### Task 4: Remove Business-Level Store Implementations

**Files:**
- Delete: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/FlowgramStore.java`
- Delete: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/TaskStore.java`
- Delete: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/TraceStore.java`
- Delete: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/CancellationStore.java`
- Delete: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/LeaseStore.java`
- Delete: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/MemoryFlowgramStore.java`
- Delete: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/redis/RedisFlowgramStore.java`
- Delete: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/redis/InMemoryRedisStoreClient.java`
- Delete: `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/api/store/redis/RedisStoreClient.java`
- Delete old tests for `MemoryFlowgramStore` and `RedisFlowgramStore`.

- [x] **Step 1: Delete obsolete API and implementation files**

Remove public business store abstractions and Redis-compatible implementation because this change only keeps Memory.

- [x] **Step 2: Update imports and tests**

All remaining code imports `wang.minggen.flowgram.runtime.store.RuntimeStore` and `MemoryRuntimeStore`.

### Task 5: Verify the Reactor

**Files:**
- No new files.

- [x] **Step 1: Run targeted tests**

```bash
mvn -pl flowgram-runtime-core -Dflowgram.editor.build.skip=true test
```

- [x] **Step 2: Run starter/bridge reactor tests**

```bash
mvn -pl flowgram-runtime-bridge,flowgram-runtime-spring-boot-starter -am -Dflowgram.editor.build.skip=true test
```

- [x] **Step 3: Run full Maven test suite**

```bash
mvn -Dflowgram.editor.build.skip=true test
```

Expected: all modules compile and tests pass, with no references to the removed business-level store package.
