# FlowGram 单体 Store-First Runtime 设计文档

> 2026-06-13 更新：Store 方案已按集成诉求简化。对外不再暴露业务型 `FlowgramStore` / `TaskStore` / `TraceStore` / `LeaseStore`，也不在当前阶段实现 Redis/DB store。运行时现在通过 `WorkflowRuntime.builder().store(new MemoryRuntimeStore()).build()` 接收低语义 `RuntimeStore` 缓存后端；task、trace、canvas、cancel、lease 的 key 规则和类型转换下沉到 runtime 内部 `WorkflowStateStore`。

## 背景

`flowgram-runtime-sdk` 目前已经形成了三块可运行的闭环能力：

- `flowgram-editor`：负责画布编辑、节点配置、运行态轮询和运行结果展示。
- `flowgram-runtime-core`：负责工作流 schema、校验、执行引擎、内置 executor、运行报告、调试服务和内存任务保留。
- `flowgram-runtime-bridge`：负责面向业务的画布保存/加载、组件注册和 runtime bridge API。

下一阶段目标不是立刻建设分布式平台，而是让单体 Spring Boot 应用可以内嵌 FlowGram，完成编辑和运行。设计上仍然要保留清晰的多机演进路径：未来优先通过把默认 Memory Store 替换成 Redis Store 来支持多机查询、取消和后续分布式执行，而不是重写 runtime engine、bridge、editor client 或宿主项目 API。

## 目标

- 优先支持单体 Spring Boot 内嵌集成。
- 默认使用内存存储任务、trace、画布状态、日志和取消状态。
- 定义可由 Redis 实现的 store 抽象，未来支持多机查询，并进一步支持分布式执行。
- P0 运行安全和正确性优先于更宽泛的扩展能力。
- 让宿主项目通过稳定 SPI 扩展 flow 存储、组件目录、运行日志和查询。
- 在存储实现变化时，保持 editor 和 bridge API 稳定。

## 非目标

- 第一阶段不建设完整分布式 worker 系统。
- 单体使用不要求依赖 Redis。
- 不把 `CompletableFuture` 作为可持久化任务模型。
- 不把宿主业务存储表结构耦合到 runtime 内部。
- 本阶段不重设计 editor UI。

## 推荐方案

采用 Store-first 的单体架构。

第一版以 `MemoryFlowgramStore` 作为默认实现。`WorkflowRuntime`、`WorkflowTaskManager`、`ExecutionTrace` 和 `FlowRuntimeBridge` 应依赖 store 接口，而不是直接依赖内部 memory-only 对象。

未来 `RedisFlowgramStore` 实现同一组接口后，多机部署可以在实例之间共享任务状态、日志、事件、画布状态、取消标记和执行结果。真正的分布式执行可以在后续通过 queue 和 lease 语义继续扩展同一套 store。

## 架构

```text
Host Spring Boot Application
  -> flowgram-runtime-spring-boot-starter
    -> WorkflowRuntime
    -> FlowRuntimeBridge
    -> ComponentRegistry
    -> FlowgramStore
      -> MemoryFlowgramStore 默认实现
      -> RedisFlowgramStore 未来实现
    -> CanvasRepository
    -> Runtime REST APIs
    -> Canvas REST APIs
    -> Component REST APIs
    -> Editor static resources
```

单体阶段 runtime engine 仍然在当前进程内执行。关键变化是：可观测的执行状态通过 store 接口写入。这样任务查询、取消和日志不再依赖某一个 Java 内存对象图。

## 模块边界

### `flowgram-runtime-core`

负责：

- 工作流校验。
- 工作流执行引擎。
- Node executor SPI。
- 内置 executors。
- Runtime 任务生命周期。
- Runtime store SPI。
- Execution trace 事件模型。
- Memory store 实现。

`core` 不应依赖 `bridge` 或 Spring。

### `flowgram-runtime-bridge`

负责：

- 业务画布 repository 抽象。
- 组件目录抽象。
- 面向业务的运行 API。
- Adapter 层请求和响应模型。

`bridge` 可以依赖 `core`。

### `flowgram-runtime-spring-boot-starter`

负责：

- Spring Boot 自动配置。
- 默认 bean 装配。
- REST controllers。
- Editor 静态资源映射。
- 配置属性。

starter 应是可选模块。非 Spring 应用仍然可以直接使用 `core` 和 `bridge`。

### `flowgram-editor`

负责：

- 画布编辑。
- 节点配置。
- Runtime 轮询。
- 日志和报告展示。
- 组件目录渲染。

editor 应消费稳定 HTTP API，不需要感知后端使用的是 Memory Store 还是 Redis Store。

## Store 模型

对宿主项目来说，公开 store 抽象应该是一个统一集成点；内部按职责拆分。

```java
public interface FlowgramStore extends TaskStore, TraceStore, CancellationStore, LeaseStore {
}
```

### `TaskStore`

职责：

- 创建任务记录。
- 读取任务记录。
- 更新任务状态。
- 持久化最终输出。
- 持久化失败信息。
- 按保留策略过期任务。

建议字段：

- `taskId`
- `workflowId` 或 `canvasKey`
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

职责：

- 追加执行日志。
- 追加执行事件。
- 持久化节点画布状态。
- 持久化节点快照。
- 按 cursor 或 sequence 查询日志和事件。
- 按 version 查询画布状态。
- 构建或读取运行报告。

建议字段：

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

职责：

- 标记任务已请求取消。
- 让 runtime 执行链路检查取消状态。
- 让取消状态在未来 Redis 多机部署下可见。

`cancel(taskId)` 不应只依赖 `CompletableFuture.cancel(true)`，还应把取消标记写入 store。

### `LeaseStore`

职责：

- 获取执行所有权。
- 续约执行所有权。
- 释放执行所有权。
- 检测过期所有权。

对单体 Memory 实现来说，lease 行为可以简单且本地化。但接口仍应存在，这样未来 Redis 可以用它避免多个实例重复执行同一个任务。

## Memory Store 行为

`MemoryFlowgramStore` 是单体使用的默认实现。

它需要：

- 在内存中保存任务记录。
- 在内存中保存日志和事件。
- 在内存中保存画布状态版本。
- 在内存中保存取消标记。
- 执行保留数量和 TTL 限制。
- 提供线程安全访问。
- 支持按 `sinceSequence` 和 `sinceVersion` 增量查询。

它不需要：

- 进程重启后的持久化。
- 跨实例协调。
- 中断任务恢复。

## Redis Store 兼容性

第一阶段不要求实现 `RedisFlowgramStore`，但第一阶段的设计必须为它保留路径。

未来 Redis 行为：

- 任务记录存储到 `task:{taskId}`。
- 日志使用 append-only list 或 stream。
- 事件使用 append-only list 或 stream。
- 画布状态保存最新 version，并可选保留历史。
- 取消标记存储到 `cancel:{taskId}`。
- Lease 存储到带过期时间的 `lease:{taskId}`。
- Sequence 使用原子自增生成。
- Version 使用原子自增生成。

Redis 第一里程碑应支持多机查询和多机取消。后续里程碑再增加分布式 queue 和 worker 执行。

## Runtime 生命周期

### 任务创建

```text
POST run request
  -> validate schema
  -> create task in FlowgramStore
  -> acquire local execution lease
  -> submit execution to local executor
  -> return taskId
```

### 节点执行

```text
node start
  -> check cancellation
  -> write NODE_START event/log
  -> execute node with timeout
  -> write NODE_SUCCESS or NODE_FAILED event/log
  -> update canvas state version
```

### 取消任务

```text
cancel(taskId)
  -> write cancellation flag to FlowgramStore
  -> cancel local future when present
  -> node execution loop checks flag between nodes
  -> HTTP/script/LLM executors receive cancellation context where possible
```

### 查询报告

```text
GET report/logs/events/canvas-state
  -> read from FlowgramStore
  -> apply sinceSequence/sinceVersion
  -> return stable API response
```

## P0 安全和正确性

这些内容必须在生产暴露前完成。

### MagicScript 沙箱

当前风险：

- `CodeNodeExecutor` 和表达式求值可以执行用户可控脚本。

设计要求：

- 增加脚本策略对象。
- 限制 import 和 class 访问。
- 禁止文件系统、进程、网络、反射和不安全系统访问。
- 增加执行超时。
- 增加脚本缓存限制，且编译失败不能导致缓存容量缩水。
- 返回结构化脚本错误。

### HTTP SSRF 防护

当前风险：

- HTTP 节点可以请求 localhost、内网、云元数据地址和重定向后的私有地址。

设计要求：

- 校验 URL scheme。
- 请求前解析 hostname。
- 禁止 localhost、loopback、link-local、private、multicast 和 metadata IP 段。
- 每次重定向目标都重新校验。
- 禁用不安全的自动重定向，或用带校验的重定向包装。
- 限制请求体和响应体大小。
- 日志中脱敏敏感 header 和 body 字段。

### Debug Server 防护

设计要求：

- Debug server 默认 host 必须是 localhost。
- starter 生产默认应关闭 debug server。
- 如果启用非 localhost 暴露，必须要求显式 auth hook 或 token。

### DAG 校验

当前风险：

- Validator 只检查基础结构和部分 condition port。

设计要求：

- 拒绝自环边。
- 拒绝环路。
- 拒绝不可达节点。
- 拒绝无法到达 end 节点的路径。
- 递归校验 loop/block 子图。
- 当 executor 或 component registry 可用时，校验未知 node type。

### 并行分支隔离

当前风险：

- 并行分支共享 `WorkflowState`。
- 输出通过静默 `putAll` 合并，冲突不可见。

设计要求：

- 每个并行分支 fork 独立 state。
- 输出通过显式策略合并。
- 支持策略：
  - `ERROR_ON_CONFLICT`
  - `LAST_WINS`
  - `COLLECT_ALL`
  - 自定义合并策略
- 一个分支失败时取消其他剩余分支。

### 超时和步数限制

设计要求：

- 全局 step count 必须覆盖嵌套 loop 和并行分支。
- 每个节点支持 timeout。
- Loop 节点支持最大迭代次数。
- HTTP/script/LLM 执行应尽可能感知节点 timeout 和 cancellation。

## 执行引擎演进

当前 engine 通过 while 循环向前推进，并隐式把多个 next node 当成并行分支。这对简单流程可用，但对 join、图校验和未来调度会变脆。

推荐演进：

1. 增加 `GraphAnalyzer`。
2. 增加拓扑校验。
3. 增加 ready-queue scheduler。
4. 显式化 branch 和 join 语义。
5. 保持公开 runtime API 不变。

这可以在 P0 安全工作后实现，但 store 模型不应依赖旧 engine 形态。

## Spring Boot 单体集成

后续新增 starter 模块：

```text
flowgram-runtime-spring-boot-starter
```

默认 beans：

- `FlowgramStore`: `MemoryFlowgramStore`
- `CanvasRepository`: `InMemoryCanvasRepository`
- `ComponentRegistry`
- `WorkflowRuntime`
- `FlowRuntimeBridge`

宿主应用可以覆盖任意 bean。

配置示例：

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

宿主扩展示例：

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

## 画布存储

`CanvasRepository` 应从 `save/load` 演进为面向宿主的画布持久化 SPI。

推荐方法：

- `save(BridgeCanvas canvas)`
- `load(String bizType, String bizId)`
- `list(CanvasQuery query)`
- `delete(String bizType, String bizId)`
- `history(String bizType, String bizId)`
- `loadVersion(String bizType, String bizId, String version)`

推荐元数据：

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

starter 应为内嵌 editor 和宿主项目暴露稳定 API。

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

所有 API 都不应依赖底层 store 是 memory 还是 Redis。

## 组件扩展

`ComponentDefinition` 应成为节点组件的统一描述。

推荐结构：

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

单体 starter 应允许通过 Spring beans 注册 components 和 executors。editor 继续合并本地内置组件和服务端组件。

## 可观测性和日志安全

执行日志当前会包含 inputs、outputs 和 node data。这对调试有价值，但没有脱敏就不适合生产。

设计要求：

- 增加 `PayloadRedactor`。
- 按 key 名称脱敏：
  - `authorization`
  - `cookie`
  - `token`
  - `password`
  - `secret`
  - `apikey`
- 按配置的 JSON path 脱敏。
- 写入 `TraceStore` 前完成脱敏。
- 即使详情被截断或脱敏，也保留摘要。
- 保留 error code，stack trace 是否展示应可配置。

## 错误模型

`ValidationResult` 和 runtime errors 应结构化。

推荐字段：

- `code`
- `message`
- `nodeId`
- `nodeType`
- `severity`
- `path`
- `details`

这样 editor 可以展示校验问题，宿主项目也可以把错误映射到业务日志。

## 迁移策略

### 第一步：引入 Store SPI

- 增加公开 store 接口。
- 增加 `MemoryFlowgramStore`。
- 保持现有 runtime 行为。
- 任务状态和 trace 写入都经过 store。

### 第二步：P0 Runtime 加固

- 增加脚本沙箱和超时。
- 增加 HTTP SSRF 防护。
- 增加 DAG 校验。
- 增加分支状态隔离。
- 增加取消和超时检查。

### 第三步：Bridge 和 API 稳定化

- 扩展 `CanvasRepository`。
- 增加稳定 runtime REST API 模型。
- 增强 component definition。

### 第四步：Spring Boot Starter

- 增加 auto-configuration。
- 增加默认 memory beans。
- 增加覆盖点。
- 提供 editor 静态资源。

### 第五步：Redis Store

- 实现 `RedisFlowgramStore`。
- 支持跨实例查询。
- 支持跨实例取消。
- 增加 lease 语义。

### 第六步：分布式执行

- 增加 task queue。
- 增加 worker lease renewal。
- 增加 worker heartbeat。
- 增加过期任务处理。
- 增加恢复或终态失败策略。

## 验收标准

### 单体 MVP

- Spring Boot 宿主应用可以在 `/flow` 内嵌 editor。
- Spring Boot 宿主应用可以注册自定义节点和组件。
- Spring Boot 宿主应用不写存储代码即可使用默认 memory store。
- Spring Boot 宿主应用可以替换 `CanvasRepository`。
- Spring Boot 宿主应用可以替换 `FlowgramStore`。
- 任务报告、日志、事件和画布状态都通过 store-backed API 读取。
- 取消任务会写入 store 标记，并影响 runtime 执行。
- P0 安全检查能阻止不安全脚本和 SSRF 执行。

### 未来 Redis 里程碑

- 两个应用实例可以通过 Redis 查询同一个任务的日志和报告。
- 一个实例发起的取消请求对另一个实例可见。
- Lease 语义能防止 queued task 被重复执行。
- 从 memory 切换到 Redis 时，editor API 不变。

## 测试策略

Core 测试：

- Memory task 生命周期。
- Memory trace append 和增量查询。
- Cancellation flag 行为。
- DAG cycle 拒绝。
- Self-edge 拒绝。
- Unreachable node 拒绝。
- No-end-path 拒绝。
- 并行分支 state 隔离。
- Merge conflict 策略。
- Script timeout。
- Script sandbox 拒绝。
- HTTP localhost 拒绝。
- HTTP private IP 拒绝。
- HTTP redirect-to-private 拒绝。
- 日志脱敏。

Bridge 测试：

- 自定义 canvas repository 注入。
- Component registry 按 category 和 biz type 过滤。
- Canvas 不存在返回业务错误。
- Bridge shutdown 关闭 runtime 资源。

Starter 测试：

- 默认 memory store bean 创建。
- 宿主提供的 store bean 覆盖。
- 宿主提供的 canvas repository 覆盖。
- Runtime API controller smoke tests。
- Editor 静态资源映射 smoke tests。

## 待决策项

实现计划前需要确认：

- `FlowgramStore` 是一个公开总接口，还是作为可分别注入的 `TaskStore`、`TraceStore`、`LeaseStore` facade。
- RedisStore 的日志和事件使用 Redis Streams 还是 lists。
- 节点 timeout 默认值放在 runtime options、component definition 还是 node data。
- Debug server 继续留在 `core`，还是在 Spring 使用场景下移到 starter 配置之后。
