# FlowGram Runtime SDK 系统优化文档

## 1. 背景

当前 `flowgram-runtime-sdk` 已经形成了三块核心能力：

- 前端 `flowgram-editor`：负责画布编辑、节点配置、节点运行、运行日志展示。
- 后端 `flowgram-runtime-core`：负责 schema 校验、流程执行、节点 executor、运行报告、调试服务。
- 业务桥接 `flowgram-runtime-bridge`：负责业务画布保存/加载、组件注册、Spring Boot 或普通后端接入。

系统已经具备可运行的基础闭环，但组件扩展、画布组件选择、前后端组件协议、运行态治理、分布式运行等能力还需要进一步体系化。

本文档用于梳理后续优化空间，不包含本轮代码改动。

## 2. 总体目标

下一阶段建议围绕“组件协议”和“运行态扩展”两个方向演进。

核心目标：

- 前端、后端、业务方围绕同一份组件定义工作。
- 画布可以按业务选择可用组件。
- 新增组件时尽量少改前端代码。
- 后端 executor 注册、组件注册、画布 schema 保持一致。
- runtime 具备从单机 memory 扩展到 Redis/DB/分布式 worker 的能力。
- 运行日志、节点入参/出参、错误堆栈、调试信息可追踪、可复制、可排查。

## 3. 当前系统现状

### 3.1 前端编辑器

当前前端节点通过 `flowgram-editor/src/nodes/index.ts` 中的 `nodeRegistries` 注册。

节点面板通过 `NodeList` 读取本地 `nodeRegistries`，再根据 registry 的 `meta.nodePanelVisible`、容器限制、`canAdd` 等规则决定是否展示。

当前特点：

- 节点定义主要在前端本地。
- 节点名称、图标、表单、默认数据由前端 registry 维护。
- 运行时通过 `WorkflowRuntimeService` 调后端接口。
- 页面模式已支持 `type=log/view/edit`。
- 前端已有 `registerFlowRuntime`，可注册 `load/save`、`nodeRegistries` 和服务端组件目录 `components`。
- server runtime 模式下，内置 `FlowPage` 可以按 URL 参数加载服务端组件目录。
- 节点面板已支持本地 registry 与服务端 component catalog 合并展示，并具备搜索、分组和禁用原因展示的第一版能力。

主要不足：

- 前端 `FlowNodeRegistry`、后端 `NodeExecutor`、bridge `ComponentDefinition` 之间还没有完整统一协议。
- 服务端组件目录已具备第一版，但动态表单、动态 registry 工厂、组件版本兼容和权限策略仍需完善。
- 组件分类、搜索、业务过滤、禁用原因展示已完成基础能力，仍需继续增强最近使用、收藏、权限解释和远端渲染能力。
- 画布保存按钮当前仍偏 demo 行为，业务保存链路需要更稳定的 UI 反馈。

### 3.2 后端 runtime

当前后端 `WorkflowRuntime` 支持：

- 默认 executor 注册。
- 自定义 executor 注册。
- schema validate。
- 全流程运行。
- 单节点运行。
- report/result/logs/events/canvasState。
- task retention。
- observability payload 限制。
- debug HTTP server。

主要不足：

- `WorkflowValidator` 已支持基础结构、重复节点、start 数量和条件分支端口校验，但 executor/component/schema 联合校验仍需继续增强。
- executor registry 与 bridge component registry 没有统一。
- task store 已有 memory 治理方向，但还不是完整分布式抽象。
- report 查询以轮询为主，还没有 SSE/WebSocket 或长轮询。
- 执行引擎还是单机模型，未来 worker 化需要进一步抽象。

### 3.3 Bridge 业务接入

当前 `flowgram-runtime-bridge` 已有：

- `FlowRuntimeBridge`
- `CanvasRepository`
- `InMemoryCanvasRepository`
- `ComponentRegistry`
- `ComponentDefinition`
- `FlowRuntimeBridgeAdapter`

主要不足：

- `ComponentDefinition` 字段较少，无法完整描述前端渲染、表单、端口、输出、运行能力。
- `ComponentRegistry` 已支持按 `type` 覆盖去重、按 `category`/`bizType` 过滤，但缺少版本选择、覆盖策略和冲突提示。
- `CanvasRepository` 只有 save/load，缺少版本、草稿、历史、删除、列表、权限等能力。
- bridge 与 debug server/runtime API 尚未形成完整 Spring Boot starter 风格的统一接入面。

### 3.4 当前架构边界

当前模块边界整体合理：

- `flowgram-runtime-core`：运行时核心，包含 schema、domain document/state、validator、执行引擎、node executor SPI、内置节点、观测、debug HTTP server 和内存 store。
- `flowgram-runtime-bridge`：业务接入层，负责业务画布 `bizType`/`bizId` 保存加载、组件目录注册与过滤、面向 controller/starter 的 adapter。
- `flowgram-editor`：画布编辑器和运行时前端客户端，负责编辑、节点配置、组件选择、运行日志/报告展示。

需要继续把控的边界：

- core 不应依赖 bridge；bridge 可以依赖 core。
- debug HTTP server 属于 core 的本地调试能力，业务 API 编排属于 bridge/starter。
- 前端 `FlowNodeRegistry`、bridge `ComponentDefinition`、core `NodeExecutor` 需要逐步收敛协议，但不应让前端 UI 细节侵入 core executor。
- `api` 包当前包含入口、执行引擎和任务管理，后续可以把内部执行实现迁往 `engine` 或 internal 包，保持对外 API 更清晰。

## 4. 核心优化方向

## 4.1 统一组件协议

当前系统中“组件”存在三种形态：

- 前端 `FlowNodeRegistry`
- 后端 `NodeExecutor`
- bridge `ComponentDefinition`

建议将它们统一到一个组件协议下。

建议结构：

```ts
ComponentDefinition {
  type: string;
  version: string;
  title: string;
  category: string;
  description?: string;
  icon?: string;
  tags?: string[];

  frontend?: {
    registryType?: string;
    formSchema?: object;
    defaultData?: object;
    renderMode?: "builtin" | "dynamic" | "remote";
  };

  runtime?: {
    executorType: string;
    inputSchema?: object;
    outputSchema?: object;
    configSchema?: object;
    capabilities?: string[];
  };

  ports?: {
    inputs?: object[];
    outputs?: object[];
  };

  permission?: {
    bizTypes?: string[];
    roles?: string[];
  };
}
```

目标：

- 前端节点面板可以读取组件定义。
- 后端 executor 可以根据组件定义校验配置。
- 业务方可以注册组件目录。
- 画布 schema 中的节点 type 能稳定映射到 executor。

优先级：高。

## 4.2 动态组件目录

建议后端提供组件目录接口：

```text
GET /api/runtime/components
GET /api/runtime/components?bizType=xxx
GET /api/runtime/components?category=xxx&bizType=xxx
```

前端节点面板数据来源改为：

```text
内置组件 + 业务前端注册组件 + 服务端动态组件
```

组件面板需要支持：

- 已完成第一版：分类展示、搜索、按 `bizType` 拉取服务端目录、不可用组件展示禁用原因。
- 待增强：最近使用、收藏、按画布模式过滤、权限说明、组件版本兼容提示。

优先级：高。

## 4.3 画布组件选择能力

当前 `NodeList` 只是简单遍历 `nodeRegistries`。

建议升级为组件选择器：

- 左侧分类。
- 右侧组件列表。
- 顶部搜索。
- 支持中文名、英文 type、描述搜索。
- 显示组件图标、名称、描述。
- hover 展示更多说明。
- 禁用时展示原因，例如：
  - 当前容器不可添加。
  - 当前业务无权限。
  - 后端未注册 executor。
  - 当前模式只读。

建议分类：

- 基础组件
- 数据处理
- HTTP/API
- 条件/控制流
- AI/LLM
- 业务组件
- 自定义组件

优先级：高。

## 4.4 前后端 schema 契约

建议明确三类 schema：

- `configSchema`：节点配置表单 schema。
- `inputSchema`：节点运行输入 schema。
- `outputSchema`：节点输出 schema。

运行前校验：

- 节点 type 是否存在。
- executor 是否存在。
- config 是否符合 configSchema。
- 引用路径是否有效。
- 输出定义是否合法。
- 分支端口是否匹配。

保存前校验：

- 画布结构是否合法。
- 节点配置是否合法。
- 组件版本是否兼容。

优先级：高。

## 4.5 通用输出解构

当前输出解构已开始作为通用能力考虑。

建议固化为 runtime engine 层能力，而不是 HTTP 节点私有能力。

建议结构：

```ts
outputsMapping: [
  {
    name: "userId",
    path: "$.body.data.id",
    type: "string",
    defaultValue: null
  }
]
```

运行顺序：

```text
executor 原始输出
  -> NodeOutputResolver.applyDeclaredOutputs
  -> 通用 outputsMapping 解构
  -> storeNodeOutputs
  -> trace.nodeSuccess
```

好处：

- HTTP、代码、LLM、业务组件都可复用。
- 日志里可以统一展示“原始输出”和“解构输出”。
- 变量引用体验更一致。

优先级：高。

## 4.6 配置表单组件化

当前 HTTP、代码、条件等节点各自有配置实现。

建议抽通用表单组件：

- `FlowValueInput`：支持常量、引用、模板、表达式。
- `CodeEditorField`：所有代码/表达式输入统一多行、弹窗编辑。
- `OutputMappingEditor`：输出解构。
- `SchemaEditor`：JSON Schema 编辑。
- `KeyValueEditor`：headers、params、变量定义。
- `ConditionEditor`：条件组合。
- `VariableRefPicker`：变量选择。

原则：

- 尽量使用 `form-materials` 现有组件。
- 表达式/代码输入至少 5 行。
- 长配置支持弹窗编辑。
- 字段中文展示，内部字段保留英文。

优先级：中高。

## 4.7 Runtime 运行态治理

当前 runtime 已有 `WorkflowTaskManager`、task retention、observability options。

建议继续抽象：

- `TaskStore`
- `TraceStore`
- `TaskQueue`
- `TaskScheduler`
- `WorkerRegistry`
- `TaskLeaseManager`
- `RuntimeResourceManager`

memory 版本作为默认实现。

未来扩展：

- Redis task store。
- DB task store。
- Redis queue。
- 分布式 worker。
- 运行租约。
- worker heartbeat。

优先级：高。

## 4.8 分布式运行架构

建议未来架构：

```text
前端 / 业务系统
  -> Runtime API Server
  -> TaskStore 创建任务
  -> TaskQueue 投递任务
  -> Worker 领取任务
  -> WorkflowExecutionEngine 执行
  -> TraceStore 写入日志和节点状态
  -> 前端读取 report/logs/events
```

需要解决：

- taskID 全局唯一。
- 多 worker 领取任务互斥。
- worker 异常退出后任务可恢复或标记失败。
- report 查询可跨机器。
- cancel 能通知正在执行的 worker。
- trace 写入支持高频和限流。

优先级：中高。

## 4.9 运行报告与日志体系

当前 report/logs/events 已有基础能力。

建议增强：

- report 支持增量版本。
- logs/events/snapshots 分开查询。
- 节点日志展示：
  - 入参
  - 出参
  - 节点配置
  - 原始输出
  - 解构输出
  - 耗时
  - 错误堆栈
- 前端支持：
  - 搜索日志
  - 复制日志
  - 下载运行报告
  - 节点时间线
  - 失败节点定位
  - JSON 弹窗查看

HTTP 节点建议额外展示：

- pre script 输入和输出。
- request headers/body。
- response status/body。
- post script 输入和输出。
- output mapping 结果。

优先级：中高。

## 4.10 HTTP 节点能力增强

HTTP 节点建议继续按职责拆分：

```text
config parser
  -> expression resolver
  -> request builder
  -> pre script processor
  -> http client executor
  -> response parser
  -> post script processor
  -> output mapper
```

建议增强：

- content-type 自动推断。
- 认证配置：
  - Bearer Token
  - Basic Auth
  - API Key
  - 自定义签名脚本
- 重试策略：
  - 固定间隔
  - 指数退避
  - 指定状态码重试
- mock response。
- 请求/响应大小限制。
- 敏感 header 脱敏。
- SSL、代理、连接池高级配置。

优先级：中。

## 4.11 条件判断节点增强

当前条件判断已支持多分支和多条件。

建议继续增强：

- 条件组嵌套。
- 支持且/或/非。
- 默认分支。
- 分支拖拽排序。
- 分支名称在连线上展示。
- 操作符中文展示：
  - 等于
  - 不等于
  - 包含
  - 不包含
  - 大于
  - 小于
  - 为空
- 后端 report 返回 selectedBranchName。

优先级：中。

## 4.12 保存加载体系

当前前端支持业务注册 `load/save`，bridge 支持 `CanvasRepository`。

建议扩展：

```text
GET /api/canvas?bizType=xxx&bizId=xxx
POST /api/canvas
GET /api/canvas/list?bizType=xxx
DELETE /api/canvas?bizType=xxx&bizId=xxx
GET /api/canvas/history?bizType=xxx&bizId=xxx
```

画布元数据建议包括：

- bizType
- bizId
- name
- version
- schemaVersion
- editorVersion
- componentVersions
- createdAt
- updatedAt
- createdBy
- updatedBy

建议能力：

- 自动保存。
- 草稿。
- 历史版本。
- 回滚。
- 保存失败 UI 提示。
- 保存前校验。

优先级：中高。

## 4.13 Spring Boot 桥接优化

建议将 bridge 做成更完整的 starter 能力。

Spring Boot starter 可自动提供：

- runtime bean。
- bridge adapter bean。
- component registry bean。
- canvas repository bean。
- runtime API controller。
- canvas API controller。
- component API controller。
- flow editor 静态资源 handler。

配置示例：

```yaml
flowgram:
  runtime:
    debug-server-enabled: true
    max-execution-steps: 1000
  editor:
    enabled: true
    base-path: /baseurl/flow
    resource-mode: classpath
  cors:
    enabled: true
```

优先级：中。

## 4.14 静态资源与 devServer

当前已考虑 dist 打包进 runtime 资源。

建议支持三种模式：

- `classpath`：读取 jar 内静态资源。
- `file`：读取本地 dist。
- `devserver`：后端代理前端 dev server。

devserver 模式建议：

- 后端统一暴露 `/flow`。
- 静态资源代理到前端 dev server。
- runtime API 仍走后端。
- 减少 CORS 配置复杂度。

优先级：中。

## 4.15 校验体系

当前 `WorkflowValidator` 偏基础。

建议补充：

- start/end 数量校验。
- edge source/target 存在校验。
- node type 存在校验。
- executor 存在校验。
- component definition 存在校验。
- 分支端口校验。
- 条件分支必须有默认或可达分支。
- 节点必填配置校验。
- 引用路径校验。
- 输出 schema 校验。
- 循环和容器规则校验。

优先级：高。

## 4.16 安全治理

重点风险：

- magic-script 脚本执行。
- HTTP 节点 SSRF。
- 日志敏感信息泄漏。
- 业务组件权限。

建议：

- 脚本沙箱。
- 禁止脚本访问危险类、文件、系统命令。
- HTTP 节点限制内网地址。
- header/body 脱敏。
- 节点执行权限校验。
- 按 bizType 控制组件可见。
- 按租户隔离 task、canvas、logs。

优先级：高。

## 4.17 前端体验优化

建议：

- 节点面板分类和搜索。
- 节点配置抽屉错误定位。
- 节点标题双击改名。
- 右键菜单中文化。
- 节点运行按钮 hover 展示。
- 运行结果弹窗：
  - 搜索
  - 复制
  - 下载
  - 字段折叠
  - 大 JSON 查看
- 失败节点自动定位。
- 运行中状态清晰展示。
- 页面模式标识：
  - 编辑
  - 查看
  - 日志

优先级：中。

## 4.18 可测试性

前端建议引入更正式的测试框架：

- vitest
- react testing library

前端重点测试：

- schema migration。
- node default data。
- runtime polling。
- value formatter。
- condition editor。
- component selector。

后端重点测试：

- executor unit test。
- execution engine integration test。
- runtime API test。
- bridge test。
- component registry test。
- canvas repository test。
- static resource test。

建议增加契约测试：

- 前端 node data 与后端 parser 对齐。
- component definition 与 executor 对齐。
- report schema 与前端日志组件对齐。

优先级：中。

## 5. 分阶段实施路线

### 阶段一：组件协议统一

目标：

- 定义统一 `ComponentDefinition/NodeSpec`。
- bridge registry 支持 type 去重、版本、bizType。
- 前端节点面板支持组件协议输入。

建议产出：

- `ComponentDefinition` 新模型。
- `/api/components` 接口。
- 前端 `ComponentCatalogService`。
- 节点面板分类/搜索基础版。

### 阶段二：画布组件选择

目标：

- 画布可按业务选择组件。
- 组件可禁用并展示原因。
- 业务方可注册组件。

建议产出：

- 组件选择器 UI。
- 分类、搜索、最近使用。
- bizType 过滤。
- 组件权限过滤。

### 阶段三：配置和输出通用化

目标：

- 抽通用 FlowValueInput。
- 抽通用 OutputMappingEditor。
- 输出解构进入 runtime 通用层。

建议产出：

- 通用表单组件。
- 通用输出解构协议。
- 后端 NodeOutputResolver 增强。
- HTTP/Code/LLM 统一接入。

### 阶段四：运行态治理

目标：

- task/report/logs/events 抽象为可替换 store。
- memory 版本稳定。
- 为 Redis/DB 做接口准备。

建议产出：

- TaskStore。
- TraceStore。
- TaskRetentionOptions 完整化。
- report 增量查询。

### 阶段五：Spring Boot starter

目标：

- 业务项目低成本接入。

建议产出：

- runtime starter。
- 自动配置。
- controller。
- 静态资源 handler。
- devserver 代理。

### 阶段六：分布式运行

目标：

- 支持多机执行。
- 支持 Redis/DB store。
- 支持 worker。

建议产出：

- TaskQueue。
- WorkerRegistry。
- TaskLeaseManager。
- Redis implementation。
- DB history store。

## 6. 优先级汇总

| 优先级 | 优化项 |
| --- | --- |
| 高 | 统一组件协议 |
| 高 | 动态组件目录 |
| 高 | 画布组件选择 |
| 高 | schema/executor/component 校验 |
| 高 | 通用输出解构 |
| 高 | 安全治理 |
| 中高 | Runtime store/trace/task 抽象 |
| 中高 | 运行报告增强 |
| 中高 | 保存加载体系 |
| 中 | HTTP 节点增强 |
| 中 | 条件判断增强 |
| 中 | Spring Boot starter |
| 中 | 静态资源/devserver 模式 |
| 中 | 前端体验优化 |
| 中 | 自动化测试体系 |

## 7. 推荐下一步

建议下一步先做“组件协议统一”和“运行契约治理”。

原因：

- 这是后续业务扩展的入口。
- 可以解决前端 registry 和后端 component registry 分裂问题。
- 可以让业务方通过 bridge 注册组件。
- 画布已可按 bizType 动态展示服务端组件，下一步需要把组件定义、executor 和 schema 校验打通。
- 可以为后续动态表单、输出解构、executor/component 联合校验打基础。

建议下一版范围控制为：

- 扩展 `ComponentDefinition` 的 runtime/frontend/ports/permission 元数据。
- 增加组件版本、覆盖策略和冲突提示。
- 增强 `WorkflowValidator` 的 executor/component/schema 联合校验。
- 固化 runtime API/report/flow value 字段常量，避免前后端契约漂移。
- 服务端返回更多配置元数据后，前端完善远端组件动态表单和动态 registry 工厂。

## 8. 总结

当前系统已经完成了基础运行闭环，下一阶段不建议继续只做单个节点增强，而应该把“节点”升级为“组件协议”。

统一组件协议后，前端画布、后端 executor、bridge 业务注册、画布保存、运行日志和分布式执行都可以围绕同一套模型演进。这样后续新增组件、业务定制、Spring Boot 接入、多机运行都会更自然，也更容易测试和维护。

## 9. 实施记录

### 2026-06-06 组件协议与组件目录第一版

已完成：

- 后端 `ComponentDefinition` 补充 `version`、`icon`、`tags`、`bizTypes` 等组件元数据。
- 后端 `ComponentRegistry` 改为按 `type` 去重，并支持按 `category`、`bizType` 过滤。
- bridge API 支持 `listComponents(category, bizType)`。
- core debug HTTP server 增加可扩展端点注册能力。
- bridge 构建后自动暴露 `/api/runtime/components`，返回服务端组件目录。
- 前端运行时注册支持 `components`。
- 前端服务端客户端支持 `ListComponents({ category, bizType })`。
- 内置 `FlowPage` 在 server runtime 模式下自动按 URL `bizType` 拉取组件目录。
- 节点面板改为本地 registry + 服务端 component catalog 合并展示。

已验证：

- 前端组件目录合并单测通过。
- 前端 `ts-check` 通过。
- 前端 `lint` 通过，剩余 3 条为历史 unused-disable warning。
- 后端 core debug server 与 bridge 组件目录相关测试通过。

下一步：

- 服务端返回更多配置元数据后，前端继续完善远端组件的动态表单和动态 registry 工厂。
- 组件选择器继续增强最近使用、收藏、权限说明和版本兼容提示。

### 2026-06-06 组件选择器体验优化

已完成：

- 前端组件目录补充搜索过滤能力，支持按标题、类型、分类、描述、版本、标签匹配。
- 前端组件目录补充分组能力，内置基础、流程、逻辑、集成、AI、业务等分类中文名。
- 节点面板增加搜索框。
- 节点面板按分类展示组件数量和组件列表。
- 节点面板展示不可添加组件，并通过文案和悬浮提示展示禁用原因。
- 远端存在但前端未接入 registry 的组件会显示为禁用，原因是“组件未接入前端渲染器”。

已验证：

- 前端组件目录合并、搜索、分组单测通过。
- 前端 `ts-check` 通过。
- 前端 `lint` 通过，剩余 3 条为历史 unused-disable warning。

### 2026-06-08 架构治理与文档纠偏

已完成：

- 新增 `RuntimeDefaults`，收敛 runtime worker、debug HTTP worker、store、task retention、observability、静态资源 buffer 等默认值。
- 新增 `RuntimeApiFields`、`ReportFields`、`FlowValueFields`，减少 HTTP API、运行报告和 FlowGram value 结构中的裸字符串。
- 增强 `WorkflowValidator`，补充节点空值、重复节点 ID、start 数量和 condition 分支端口校验。
- `ConditionNodeExecutor` 改为基于常量和 `switch` 的 operator 分发，并补齐操作符常量。
- `RuntimeDebugHttpServer` 抽取统一 endpoint 注册方法，减少重复匿名 handler 注册代码。
- `InMemoryCanvasRepository` 使用 `CanvasKey` 值对象，避免 `bizType`/`bizId` 包含分隔符时发生 key 碰撞。
- 新增 `BridgeErrorCode`，统一 bridge 默认错误码。
- 新增 `LoopNodeExecutor`，将 loop 语义从 `WorkflowExecutionEngine` 下沉到节点执行器，避免引擎按节点类型特判。
- 新增 `SubWorkflowExecutor` 和 `NodeTraceContext`，复合节点可通过受控接口执行内部子图，并向日志/snapshot 传递 loop 轮次上下文。
- `WorkflowExecutionEngine` 支持同节点多条无条件出边并行执行，并按出边顺序合并分支输出；带 sourcePort 的条件/分支出边仍按 `branch` 单路选择。
- `WorkflowState` 的变量读写改为同步访问，避免并行分支共享运行态时出现竞态。
- 节点运行报告支持按 `loopIteration` 分 tab 查看每次循环内部节点执行情况。
- 修正文档中关于动态组件目录、组件选择器、ComponentRegistry 过滤能力的过期描述。

已验证：

- `WorkflowValidationTest` 通过。
- `FlowRuntimeBridgeAdapterTest` 通过。
- `BuiltinControlNodeExecutorTest` 覆盖 loop 默认执行器、注销 loop 后报错、loop 轮次日志和同节点多出度并行合并。
- `flowgram-runtime-core,flowgram-runtime-bridge` 全量测试通过。
- `flowgram-editor` `ts-check` 通过。

下一步：

- 继续推进远端组件动态 registry 工厂。
- 为组件 catalog 增加服务端配置 schema 与表单渲染协议。

### 2026-06-13 Runtime Store 简化

已完成：

- 将对外 Store 集成点简化为 `WorkflowRuntime.builder().store(new MemoryRuntimeStore()).build()`。
- `RuntimeStore` 改为低语义缓存 SPI，只提供 `put/get/remove`、`setIfAbsent`、`compareAndDelete`、`append/range`、`clearPrefix/clear`。
- 新增 `MemoryRuntimeStore` 作为当前唯一具体实现。
- task、trace、canvas、cancel、lease 的业务语义下沉到 runtime 内部 `WorkflowStateStore`。
- 移除业务型 `FlowgramStore`、`TaskStore`、`TraceStore`、`CancellationStore`、`LeaseStore`。
- 移除当前阶段不需要的 Redis-compatible store 实现和测试。
- Spring Boot Starter 默认暴露 `RuntimeStore` bean，宿主项目可用自定义 `RuntimeStore` bean 覆盖。

已验证：

- `MemoryRuntimeStoreTest` 通过。
- `flowgram-runtime-core` 全量测试通过。
- `flowgram-runtime-bridge,flowgram-runtime-spring-boot-starter` reactor 测试通过。
- 全量 Maven 测试通过。
