# FlowGram Monolith Store-First Runtime Design

## Background

`flowgram-runtime-sdk` already has a runnable loop across three modules:

- `flowgram-editor`: canvas editing, node configuration, runtime polling, and run result display.
- `flowgram-runtime-core`: workflow schema, validation, execution engine, built-in executors, reports, debug server, and in-memory task retention.
- `flowgram-runtime-bridge`: business-facing canvas loading/saving, component registration, and runtime bridge APIs.

The next target is not a distributed platform yet. The target is a single Spring Boot application embedding FlowGram for editing and running workflows. The design must still leave a clean path to multi-machine deployment. The preferred future migration path is replacing the default memory store with a Redis-backed store, without rewriting the runtime engine, bridge, editor client, or host application APIs.

## Goals

- Support a monolith Spring Boot integration first.
- Use memory storage by default for tasks, traces, canvas state, logs, and cancellation state.
- Define store abstractions that can later be implemented by Redis for multi-machine querying and, later, distributed execution.
- Keep P0 runtime safety and correctness work ahead of broader extension work.
- Let host projects extend flow storage, component catalog, execution logs, and querying through stable SPIs.
- Keep the editor and bridge API stable while storage implementation changes underneath.

## Non-Goals

- Do not build a full distributed worker system in the first implementation.
- Do not require Redis for monolith usage.
- Do not make `CompletableFuture` the durable task model.
- Do not couple host business storage tables to runtime internals.
- Do not redesign the editor UI as part of this phase.

## Recommended Approach

Use a store-first monolith architecture.

In the first version, `MemoryFlowgramStore` is the default implementation. `WorkflowRuntime`, `WorkflowTaskManager`, `ExecutionTrace`, and `FlowRuntimeBridge` should depend on store interfaces rather than directly depending on internal memory-only objects.

In the future, `RedisFlowgramStore` can implement the same interfaces. A multi-machine deployment can then share task status, logs, events, canvas state, cancellation flags, and execution results across instances. True distributed execution can be added later by extending the same store with queue and lease semantics.

## Architecture

```text
Host Spring Boot Application
  -> flowgram-runtime-spring-boot-starter
    -> WorkflowRuntime
    -> FlowRuntimeBridge
    -> ComponentRegistry
    -> FlowgramStore
      -> MemoryFlowgramStore by default
      -> RedisFlowgramStore in future
    -> CanvasRepository
    -> Runtime REST APIs
    -> Canvas REST APIs
    -> Component REST APIs
    -> Editor static resources
```

The runtime engine still executes in-process in the monolith phase. The important change is that the observable execution state is written through store interfaces. This makes querying, cancellation, and logs independent from a single Java object graph.

## Module Boundaries

### `flowgram-runtime-core`

Owns:

- Workflow validation.
- Workflow execution engine.
- Node executor SPI.
- Built-in executors.
- Runtime task lifecycle.
- Runtime store SPI.
- Execution trace event model.
- Memory store implementation.

`core` must not depend on `bridge` or Spring.

### `flowgram-runtime-bridge`

Owns:

- Business canvas repository abstraction.
- Component catalog abstraction.
- Business-facing run APIs.
- Adapter-level request and response models.

`bridge` may depend on `core`.

### `flowgram-runtime-spring-boot-starter`

Owns:

- Spring Boot auto-configuration.
- Default bean wiring.
- REST controllers.
- Static editor resource mapping.
- Configuration properties.

The starter should be optional. Non-Spring applications should still be able to use `core` and `bridge` directly.

### `flowgram-editor`

Owns:

- Canvas editing.
- Node configuration.
- Runtime polling.
- Logs and report display.
- Component catalog rendering.

The editor should consume stable HTTP APIs and should not know whether the backend uses memory or Redis.

## Store Model

The public store abstraction should be a single integration point for host projects, but internally it should be split by responsibility.

```java
public interface FlowgramStore extends TaskStore, TraceStore, CancellationStore, LeaseStore {
}
```

### `TaskStore`

Responsibilities:

- Create task records.
- Read task records.
- Update task status.
- Persist final outputs.
- Persist failure information.
- Expire tasks according to retention rules.

Expected fields:

- `taskId`
- `workflowId` or `canvasKey`
- `status`
- `inputs`
- `outputs`
- `errorCode`
- `errorMessage`
- `createdAt`
- `startedAt`
- `endedAt`
- `updatedAt`
- `ttl`

### `TraceStore`

Responsibilities:

- Append execution logs.
- Append execution events.
- Persist node canvas state.
- Persist node snapshots.
- Query logs and events by cursor or sequence.
- Query canvas state by version.
- Build or retrieve reports.

Expected fields:

- `taskId`
- `sequence`
- `version`
- `nodeId`
- `nodeType`
- `eventType`
- `level`
- `message`
- `inputSummary`
- `outputSummary`
- `inputDetail`
- `outputDetail`
- `dataDetail`
- `stackTrace`
- `timestamp`

### `CancellationStore`

Responsibilities:

- Mark a task as cancellation requested.
- Let runtime execution check cancellation state.
- Keep cancellation visible across future Redis-backed deployments.

`cancel(taskId)` should not rely only on `CompletableFuture.cancel(true)`. It should also write a cancellation flag into the store.

### `LeaseStore`

Responsibilities:

- Acquire execution ownership.
- Renew execution ownership.
- Release execution ownership.
- Detect expired ownership.

For the monolith memory implementation, lease behavior can be simple and local. The interface should still exist so Redis can later prevent multiple instances from executing the same task.

## Memory Store Behavior

`MemoryFlowgramStore` is the default for monolith usage.

It should:

- Store task records in memory.
- Store logs and events in memory.
- Store canvas state versions in memory.
- Store cancellation flags in memory.
- Enforce retention limits and TTL.
- Provide thread-safe access.
- Support incremental query by `sinceSequence` and `sinceVersion`.

It does not need:

- Durability after process restart.
- Cross-instance coordination.
- Recovery of interrupted tasks.

## Redis Store Compatibility

`RedisFlowgramStore` is not required in the first implementation, but the first implementation must keep the path open.

Future Redis behavior:

- Task records stored by `task:{taskId}`.
- Logs stored by append-only list or stream.
- Events stored by append-only list or stream.
- Canvas state stored by latest version plus optional history.
- Cancellation stored by `cancel:{taskId}`.
- Lease stored by `lease:{taskId}` with expiration.
- Sequence generated by atomic increment.
- Version generated by atomic increment.

The first Redis milestone should support multi-machine query and cancellation. A later milestone can add distributed queue and worker execution.

## Runtime Lifecycle

### Task Creation

```text
POST run request
  -> validate schema
  -> create task in FlowgramStore
  -> acquire local execution lease
  -> submit execution to local executor
  -> return taskId
```

### Node Execution

```text
node start
  -> check cancellation
  -> write NODE_START event/log
  -> execute node with timeout
  -> write NODE_SUCCESS or NODE_FAILED event/log
  -> update canvas state version
```

### Cancellation

```text
cancel(taskId)
  -> write cancellation flag to FlowgramStore
  -> cancel local future when present
  -> node execution loop checks flag between nodes
  -> HTTP/script/LLM executors receive cancellation context where possible
```

### Report Query

```text
GET report/logs/events/canvas-state
  -> read from FlowgramStore
  -> apply sinceSequence/sinceVersion
  -> return stable API response
```

## P0 Safety and Correctness Work

These items must be implemented before production exposure.

### MagicScript Sandbox

Current risk:

- `CodeNodeExecutor` and expression evaluation can execute user-controlled scripts.

Required design:

- Add a script policy object.
- Restrict imports and class access.
- Deny filesystem, process, network, reflection, and unsafe system access.
- Add execution timeout.
- Add script cache limits that do not shrink on compile failure.
- Return structured script errors.

### HTTP SSRF Protection

Current risk:

- HTTP node can request localhost, private networks, cloud metadata endpoints, and redirected private URLs.

Required design:

- Validate URL scheme.
- Resolve hostname before request.
- Block localhost, loopback, link-local, private, multicast, and metadata IP ranges.
- Revalidate every redirect target.
- Disable unsafe automatic redirect behavior or wrap redirects with validation.
- Limit request body size and response body size.
- Redact sensitive headers and body fields in logs.

### Debug Server Protection

Required design:

- Default debug server host must be localhost.
- Debug server should be disabled in starter production defaults.
- If enabled beyond localhost, require explicit auth hook or token.

### DAG Validation

Current risk:

- Validator checks only basic structure and some condition ports.

Required design:

- Reject self edges.
- Reject cycles.
- Reject unreachable nodes.
- Reject paths that cannot reach an end node.
- Recursively validate loop/block subgraphs.
- Validate unknown node types when executor or component registry is available.

### Parallel Branch Isolation

Current risk:

- Parallel branches share `WorkflowState`.
- Outputs are merged with silent `putAll` overwrites.

Required design:

- Fork state per parallel branch.
- Merge outputs through explicit strategy.
- Supported strategies:
  - `ERROR_ON_CONFLICT`
  - `LAST_WINS`
  - `COLLECT_ALL`
  - custom merge strategy
- Cancel remaining branches when one branch fails.

### Timeout and Step Limits

Required design:

- Global step count must include nested loops and parallel branches.
- Each node should support timeout.
- Loop nodes should support max iterations.
- HTTP/script/LLM execution should observe node timeout and cancellation where possible.

## Execution Engine Evolution

The current engine advances through a while loop and implicitly treats multiple next nodes as parallel branches. This is acceptable for simple flows, but it becomes fragile for joins, graph validation, and future scheduling.

Recommended evolution:

1. Add `GraphAnalyzer`.
2. Add topological validation.
3. Add ready-queue scheduler.
4. Make branch and join semantics explicit.
5. Keep the public runtime API unchanged.

This can be implemented after P0 safety work, but the store model should not depend on the old engine shape.

## Spring Boot Monolith Integration

Add a starter module later:

```text
flowgram-runtime-spring-boot-starter
```

Default beans:

- `FlowgramStore`: `MemoryFlowgramStore`
- `CanvasRepository`: `InMemoryCanvasRepository`
- `ComponentRegistry`
- `WorkflowRuntime`
- `FlowRuntimeBridge`

Host applications can override any bean.

Example configuration:

```yaml
flowgram:
  editor:
    enabled: true
    path: /flow
  runtime:
    max-execution-steps: 1000
    default-node-timeout-ms: 30000
  store:
    type: memory
    max-tasks: 1000
  security:
    debug-server-enabled: false
```

Example host extension:

```java
@Bean
public CanvasRepository canvasRepository(MyCanvasMapper mapper) {
  return new DatabaseCanvasRepository(mapper);
}

@Bean
public FlowgramStore flowgramStore() {
  return new MemoryFlowgramStore();
}

@Bean
public NodeExecutor customExecutor() {
  return new MyBusinessNodeExecutor();
}
```

## Canvas Storage

`CanvasRepository` should evolve from `save/load` to a host-facing canvas persistence SPI.

Recommended methods:

- `save(BridgeCanvas canvas)`
- `load(String bizType, String bizId)`
- `list(CanvasQuery query)`
- `delete(String bizType, String bizId)`
- `history(String bizType, String bizId)`
- `loadVersion(String bizType, String bizId, String version)`

Recommended metadata:

- `bizType`
- `bizId`
- `name`
- `version`
- `schemaVersion`
- `editorVersion`
- `componentVersions`
- `createdBy`
- `updatedBy`
- `createdAt`
- `updatedAt`

## Runtime REST API

The starter should expose stable APIs for the embedded editor and host project.

```text
GET  /flowgram/api/components
GET  /flowgram/api/canvas
POST /flowgram/api/canvas
GET  /flowgram/api/canvas/list
DELETE /flowgram/api/canvas

POST /flowgram/api/tasks/run
POST /flowgram/api/tasks/run-node
POST /flowgram/api/tasks/{taskId}/cancel
GET  /flowgram/api/tasks/{taskId}/result
GET  /flowgram/api/tasks/{taskId}/report
GET  /flowgram/api/tasks/{taskId}/logs
GET  /flowgram/api/tasks/{taskId}/events
GET  /flowgram/api/tasks/{taskId}/canvas-state
```

All APIs should be independent of whether the store is memory or Redis.

## Component Extension

`ComponentDefinition` should become the shared description of a node component.

Recommended shape:

```text
ComponentDefinition
  type
  version
  title
  category
  description
  icon
  tags
  frontend
    registryType
    formSchema
    defaultData
    renderMode
  runtime
    executorType
    configSchema
    inputSchema
    outputSchema
    capabilities
  ports
    inputs
    outputs
  permission
    bizTypes
    roles
    scopes
```

The monolith starter should allow components and executors to be registered by Spring beans. The editor should continue to merge built-in local components with server-provided components.

## Observability and Log Safety

Execution logs currently include inputs, outputs, and node data. This is useful for debugging, but unsafe for production without redaction.

Required design:

- Add `PayloadRedactor`.
- Redact by key names:
  - `authorization`
  - `cookie`
  - `token`
  - `password`
  - `secret`
  - `apikey`
- Redact by configured JSON paths.
- Apply redaction before writing to `TraceStore`.
- Keep summaries even when details are truncated or redacted.
- Preserve error codes and stack traces with configurable stack trace visibility.

## Error Model

`ValidationResult` and runtime errors should become structured.

Recommended fields:

- `code`
- `message`
- `nodeId`
- `nodeType`
- `severity`
- `path`
- `details`

This lets the editor display validation issues and lets host projects map errors to business logs.

## Migration Strategy

### Step 1: Introduce Store SPI

- Add public store interfaces.
- Add `MemoryFlowgramStore`.
- Keep existing runtime behavior.
- Route task status and trace writes through the store.

### Step 2: P0 Runtime Hardening

- Add script sandbox and timeout.
- Add HTTP SSRF protection.
- Add DAG validation.
- Add branch state isolation.
- Add cancellation and timeout checks.

### Step 3: Bridge and API Stabilization

- Extend `CanvasRepository`.
- Add stable runtime REST API models.
- Add component definition enhancements.

### Step 4: Spring Boot Starter

- Add auto-configuration.
- Add default memory beans.
- Add override points.
- Serve editor static resources.

### Step 5: Redis Store

- Implement `RedisFlowgramStore`.
- Support cross-instance query.
- Support cross-instance cancellation.
- Add lease semantics.

### Step 6: Distributed Execution

- Add task queue.
- Add worker lease renewal.
- Add worker heartbeat.
- Add expired task handling.
- Add recovery or terminal failure policy.

## Acceptance Criteria

### Monolith MVP

- A Spring Boot host can embed the editor at `/flow`.
- A Spring Boot host can register custom nodes and components.
- A Spring Boot host can use the default memory store without writing storage code.
- A Spring Boot host can replace `CanvasRepository`.
- A Spring Boot host can replace `FlowgramStore`.
- Task report, logs, events, and canvas state are read through store-backed APIs.
- Cancellation writes a store flag and affects runtime execution.
- P0 security checks prevent unsafe script and SSRF execution.

### Future Redis Milestone

- Two application instances can query the same task logs and reports through Redis.
- Cancellation requested on one instance is visible to another instance.
- Lease semantics prevent duplicate execution for queued tasks.
- Editor APIs do not change when switching from memory to Redis.

## Testing Strategy

Core tests:

- Memory task lifecycle.
- Memory trace append and incremental query.
- Cancellation flag behavior.
- DAG cycle rejection.
- Self-edge rejection.
- Unreachable node rejection.
- No-end-path rejection.
- Parallel branch state isolation.
- Merge conflict strategy.
- Script timeout.
- Script sandbox rejection.
- HTTP localhost rejection.
- HTTP private IP rejection.
- HTTP redirect-to-private rejection.
- Log redaction.

Bridge tests:

- Custom canvas repository injection.
- Component registry filtering by category and biz type.
- Canvas not found returns business error.
- Bridge shutdown closes runtime resources.

Starter tests:

- Default memory store bean creation.
- Host-provided store bean override.
- Host-provided canvas repository override.
- Runtime API controller smoke tests.
- Editor static resource mapping smoke tests.

## Open Decisions

These decisions should be made before implementation planning:

- Whether `FlowgramStore` should be one public interface or a facade over separately injectable `TaskStore`, `TraceStore`, and `LeaseStore`.
- Whether RedisStore should use Redis Streams or lists for logs and events.
- Whether node timeout defaults should live in runtime options, component definition, or node data.
- Whether debug server remains in `core` or moves behind starter configuration for Spring usage.

