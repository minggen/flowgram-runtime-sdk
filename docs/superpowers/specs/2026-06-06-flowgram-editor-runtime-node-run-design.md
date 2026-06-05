# FlowGram Editor Runtime Node Run Design

## 背景

本需求要增强 `flowgram-editor` 的前端节点配置和试运行能力，并同步调整 Java 后端运行时，使前端可以接入后端接口完成全流程运行和单节点运行。

当前代码现状：

- 前端位于 `flowgram-editor`，已有 HTTP、Code、Condition、MultiCondition 节点和 `testrun` 组件。
- 前端 `testrun` 当前走 `WorkflowRuntimeService.taskRun(inputs)`，调用 `TaskValidate -> TaskRun -> TaskReport`，节点上的 `NodeStatusBar` 会渲染每个节点的运行结果。
- 前端默认使用 `createRuntimePlugin({ mode: 'browser' })`，server mode 配置已存在但未启用。
- Java 后端位于 `flowgram-runtime-core`，已有 `WorkflowRuntime`、`RuntimeDebugHttpServer`、`HttpNodeExecutor`、`CodeNodeExecutor`、`ConditionNodeExecutor`。
- Java 后端已有 MagicScript 表达式服务，`CodeNodeExecutor` 当前已经通过 `ExpressionService` 执行 MagicScript，但前端 Code 节点仍显示为 JavaScript/TypeScript 编辑体验。
- Java Debug Server 当前返回 `{ success, data }` 包裹结构；前端 `WorkflowRuntimeServerClient` 当前按 FlowGram runtime-interface 裸返回读取，需要适配。
- Java `TaskReport` 当前返回 `canvasState/logs/events`，而前端节点结果面板期望 `@flowgram.ai/runtime-interface` 的 `IReport` 结构，即 `workflowStatus/reports/messages`。

## 目标

1. HTTP 节点支持配置完整请求参数。
2. Code 代码节点使用 MagicScript，而不是 JavaScript 语义。
3. 条件分支支持多条件逻辑组合，并支持多个分支出度。
4. 支持全流程试运行和每个节点的单节点运行按钮。
5. 点击运行时弹窗输入参数；可以运行整个 workflow，也可以运行单个节点。
6. 运行结果渲染在节点上，交互和展示参考现有 `testrun`。
7. 前端接入后端运行接口。
8. 后端同步补齐运行、单节点运行、报告适配、节点执行器能力。
9. 补一个开发时 `devServer` 启动的测试函数，便于本地一键启动后端调试服务并让前端连上。
10. 节点配置尽可能使用 `@flowgram.ai/form-materials` 已有组件，不重复造输入控件。
11. HTTP headers 和 body 同时支持“按字段配置”和“引用前序 object”两种配置方式。

## 推荐方案

采用“前端保留 FlowGram 表单结构，后端新增 FlowGram schema adapter + report adapter”的方案。

原因：

- 前端已经依赖 `@flowgram.ai/runtime-interface` 和 `@flowgram.ai/form-materials` 的数据结构，直接保留现状能减少 UI 改动。
- 后端当前 executor 读取的是扁平字段，例如 `url/method/body/headers/expression/script`；但前端节点数据是 `api.url/headersValues/paramsValues/body/script.content/conditions/branch`。在后端集中做 adapter 更容易测试，也避免前端每次提交前散落转换逻辑。
- 现有 `NodeStatusBar` 和 `testrun` 面板可复用，只需要让后端返回兼容的 `IReport`。

备选方案：

- 前端提交前 normalize 成 Java 后端扁平 schema：改动快，但转换逻辑会混在 UI/runtime service 中，后续节点越多越难维护。
- 后端完全改用 FlowGram runtime-interface 原始结构：长期一致性最好，但会扩大 `WorkflowRuntime`、`WorkflowDocument`、所有 executor 的改动范围。

## 前端设计

### 0. 表单组件使用原则

节点配置优先复用 `@flowgram.ai/form-materials`：

- 字段值配置：优先使用 `InputsValues`，只读展示使用 `DisplayInputsValues`。
- 单个动态值：使用 `DynamicValueInput` 或 `InjectDynamicValueInput`。
- 引用前序变量：使用 `VariableSelector` 或 `InjectVariableSelector`，并通过 schema 限制只允许选择 object/string 等目标类型。
- JSON body：使用 `JsonEditorWithVariables`。
- 文本模板 body、url：使用 `PromptEditorWithVariables`。
- 条件配置：使用 `ConditionRow`。
- 输出 schema：使用 `DisplayOutputs` 或已有 schema editor/display 组件。
- 代码编辑：优先复用 `CodeEditor`/`BaseCodeEditor` 系列；如果没有 MagicScript languageId，一期可用通用 code editor，但文案、默认值和后端语义必须是 MagicScript。

只有 `form-materials` 无法表达的交互，例如 HTTP headers/body 的“字段配置/引用 object”模式切换，才用 Semi UI 的 `Select`、`Button`、`Switch` 等基础组件包装。

### 1. HTTP 节点配置增强

现有文件：

- `flowgram-editor/src/nodes/http/index.tsx`
- `flowgram-editor/src/nodes/http/form-meta.tsx`
- `flowgram-editor/src/nodes/http/types.tsx`
- `flowgram-editor/src/nodes/http/components/*`

需要增强：

- `api.method` 支持 `GET/POST/PUT/DELETE/PATCH/HEAD`，保留现状。
- `api.url` 继续使用 `IFlowTemplateValue`，支持变量模板。
- `headersValues`、`paramsValues` 继续用 `InputsValues` 配置 key/value。
- headers 支持两种模式：
  - 字段配置模式：使用 `InputsValues` 编辑 `headersValues`。
  - object 引用模式：使用 `VariableSelector` 选择前序节点输出中的 object，保存为 `headersSource.ref`。
- params 支持两种模式：
  - 字段配置模式：使用 `InputsValues` 编辑 `paramsValues`。
  - object 引用模式：使用 `VariableSelector` 选择前序节点输出中的 object，保存为 `paramsSource.ref`。
- body 支持完整类型：
  - `none`
  - `JSON`
  - `raw-text`
  - `form-data`
  - `x-www-form-urlencoded`
  - `binary` 可作为二期，若当前后端不处理文件流则先禁用或仅支持 base64/string。
- body 支持两种来源模式：
  - 字段配置模式：根据 bodyType 使用 `JsonEditorWithVariables`、`PromptEditorWithVariables`、`InputsValues` 等组件。
  - object 引用模式：使用 `VariableSelector` 选择前序节点输出中的 object，保存为 `body.source.ref`，后端按 bodyType 序列化。
- timeout 增加校验：
  - `timeout.timeout >= 0`
  - `timeout.retryTimes >= 0`
- outputs 建议统一为：
  - `statusCode: integer`
  - `headers: object`
  - `body: string | object`

建议 HTTP 节点数据结构：

```ts
interface HTTPObjectSource {
  mode: 'fields' | 'ref';
  ref?: IFlowRefValue;
}

interface HTTPNodeData {
  api: {
    method: HTTPMethod;
    url: IFlowTemplateValue;
  };
  headersSource?: HTTPObjectSource;
  headersValues?: Record<string, IFlowConstantRefValue>;
  paramsSource?: HTTPObjectSource;
  paramsValues?: Record<string, IFlowConstantRefValue>;
  body: {
    bodyType: HTTPBodyType;
    source?: HTTPObjectSource;
    json?: IFlowTemplateValue;
    rawText?: IFlowTemplateValue;
    formDataValues?: Record<string, IFlowConstantRefValue>;
    xWwwFormUrlencodedValues?: Record<string, IFlowConstantRefValue>;
  };
}
```

兼容策略：

- 老数据没有 `headersSource/paramsSource/body.source` 时，默认按 `fields` 处理。
- object 引用模式下，字段配置值仍保留在表单数据中，用户切回字段模式时不丢失。
- object 引用模式解析出来的值必须是 object；否则运行前校验失败并在节点上显示错误。

### 2. Code 节点改为 MagicScript

现有文件：

- `flowgram-editor/src/nodes/code/index.tsx`
- `flowgram-editor/src/nodes/code/form-meta.tsx`
- `flowgram-editor/src/nodes/code/types.tsx`
- `flowgram-editor/src/nodes/code/components/code.tsx`

需要调整：

- `script.language` 从 `'javascript'` 改为 `'magic-script'`。
- 默认代码改为 MagicScript 示例，例如：

```text
return {
  key0: input + input,
  key1: ['hello', 'world'],
  key2: { key21: 'hi' }
}
```

- 编辑器文案改为 MagicScript，不再展示 `async function main({ params })`。
- 输入变量来自 `inputsValues` 解析后的节点输入，后端执行时注入到 MagicScript 上下文。
- 输出支持：
  - 如果脚本返回 object，按 object 展开为节点 outputs。
  - 如果脚本返回非 object，放入默认 key，例如 `result`。

### 3. 条件分支和多出度

现有文件：

- `flowgram-editor/src/nodes/condition/*`
- `flowgram-editor/src/nodes/multi-condition/*`

目标数据结构：

```ts
interface BranchCondition {
  key: string;
  value: ConditionRowValueType;
}

interface ConditionBranch {
  key: string;
  logic: 'and' | 'or';
  conditions: BranchCondition[];
}

interface MultiConditionData {
  title: string;
  branch: ConditionBranch[];
}
```

建议统一普通 condition 和 multi-condition：

- 普通 `condition.conditions` 可作为兼容旧数据。
- 新数据统一使用 `branch`。
- 每个 branch 对应一个动态 output port，port id 使用 `branch.key`，不要使用 field array 的临时 `branch.name`。
- 保留 `else` port。
- 后端按 branch 顺序执行：
  - branch 内按 `logic` 组合。
  - 第一个满足条件的 branch 被选中。
  - 无匹配时走 `else`。
- `NodeStatusBar` 的 snapshot `branch` 字段显示命中的 branch key 或 `else`。

### 4. 全流程运行和单节点运行

现有全流程入口：

- `flowgram-editor/src/components/testrun/testrun-button/index.tsx`
- `flowgram-editor/src/components/testrun/testrun-panel/test-run-panel.tsx`
- `flowgram-editor/src/plugins/runtime-plugin/runtime-service/index.ts`

新增单节点入口：

- 在 `flowgram-editor/src/form-components/form-header/index.tsx` 或 `flowgram-editor/src/components/base-node/index.tsx` 增加节点运行按钮。
- 按钮使用 `IconPlay`，hover tooltip 为 `Run node`。
- 只在非 readonly、非 comment/group/block-start/block-end 节点展示。
- 点击后打开运行参数弹窗。

弹窗设计：

- 复用 `TestRunForm`、`TestRunJsonInput`、`NodeStatusGroup` 的输入和结果展示。
- 支持 mode：
  - `workflow`: 全流程运行。
  - `node`: 单节点运行。
- 单节点运行弹窗标题展示节点 title。
- 输入默认值：
  - workflow mode 使用 start 节点 outputs schema。
  - node mode 使用当前节点 inputs schema；没有 inputs schema 时使用 JSON Mode 空对象。
- 运行完成后关闭弹窗不是必需，结果仍渲染在节点上。

RuntimeService 新增方法：

```ts
taskRun(inputs: WorkflowInputs): Promise<string | undefined>
nodeRun(nodeID: string, inputs: WorkflowInputs): Promise<string | undefined>
taskCancel(): Promise<void>
```

节点结果渲染：

- 保持 `NodeStatusBar` 不变或小幅增强。
- 单节点运行也通过同一个 `reportEmitter` 推送 `NodeReport`。
- 单节点运行时其他节点应 reset，目标节点展示 running/succeeded/failed 和 snapshots。

## 后端设计

### 1. API 契约

保留现有路径：

- `POST /api/runtime/validate`
- `POST /api/runtime/run`
- `GET /api/runtime/report?taskID=...`
- `GET /api/runtime/result?taskID=...`
- `POST /api/runtime/cancel`

新增：

- `POST /api/runtime/node/run`

请求：

```json
{
  "schema": {},
  "nodeID": "code_0",
  "inputs": {}
}
```

响应：

```json
{
  "success": true,
  "data": {
    "taskID": "..."
  }
}
```

前端 `WorkflowRuntimeServerClient` 需要解包：

- 如果响应是 `{ success: true, data }`，返回 `data`。
- 如果响应是裸结构，直接返回。
- 如果响应是 `{ success: false, code, message }`，转为错误或 fallback。

### 2. FlowGram schema adapter

新增后端 adapter，负责把前端节点 data 转为 executor 能处理的数据。

建议文件：

- `flowgram-runtime-core/src/main/java/wang/minggen/flowgram/runtime/schema/FlowGramNodeDataAdapter.java`

职责：

- HTTP：
  - 解析 `api.method`、`api.url`。
  - 根据 `headersSource.mode` 决定读取 `headersValues` 或解析 `headersSource.ref`。
  - 根据 `paramsSource.mode` 决定读取 `paramsValues` 或解析 `paramsSource.ref`。
  - 将 params 拼接到 URL。
  - 根据 `body.source.mode` 决定读取字段配置或解析 `body.source.ref`。
  - 按 bodyType 构造 body 和 Content-Type；object 引用模式下按目标 bodyType 序列化。
  - 读取 `timeout.timeout`、`timeout.retryTimes`。
- Code：
  - 读取 `script.content`。
  - 读取 `script.language` 并要求为 `magic-script`，兼容旧值 `javascript` 时可提示迁移。
  - 将 `inputsValues` 解析成执行输入。
- Condition：
  - 兼容旧 `expression`。
  - 兼容旧 `conditions`。
  - 支持新 `branch` 多条件组合结构。

### 3. HTTP executor

现有 `HttpNodeExecutor` 需要增强：

- 支持请求 params。
- 支持 headers。
- 支持 JSON/raw-text/form-urlencoded/form-data。
- 支持 timeout。
- 支持 retryTimes。
- 输出字段用 `statusCode`，并兼容旧 `status`。
- HTTP 4xx/5xx 不直接抛异常，仍返回 statusCode/body；网络错误才标记节点失败。

### 4. Code executor

现有 `CodeNodeExecutor` 已使用 MagicScript，但需要调整数据读取：

- 支持 `script` 为 string。
- 支持 `script` 为 `{ language, content }`。
- language 为 `magic-script` 时执行。
- 将 `inputsValues` 或单节点 inputs 解析后作为 MagicScript 上下文变量。
- 返回 object 时合并到 outputs；返回非 object 时写入 `result`。

### 5. Condition executor

现有 `ConditionNodeExecutor` 只支持单个 `expression` 并返回 `true/false`。

需要支持：

- `branch[]` 顺序匹配。
- branch 内 `conditions[]`。
- `logic: and | or`。
- ConditionRow 运算符：
  - `eq/neq/gt/gte/lt/lte`
  - `in/nin`
  - `contains/not_contains`
  - `is_empty/is_not_empty`
  - `is_true/is_false`
- 输出 `__flow_next_port` 为命中的 branch key 或 `else`。
- `ExecutionResult` 增加 `branch` 字段，供 report snapshot 展示。

### 6. 单节点运行

`WorkflowRuntime` 新增：

```java
public String runNode(NodeRunInput input)
```

`NodeRunInput` 字段：

- `WorkflowSchema schema`
- `String nodeID`
- `Map<String, Object> inputs`

执行逻辑：

- validate schema。
- 根据 nodeID 找节点。
- 初始化 state 和 trace。
- 只执行目标节点，不沿下游继续运行。
- start/end 节点可运行：
  - start：返回 inputs 或 start outputs default。
  - end：解析 inputsValues 后返回。
- 生成同样的 taskID 和 report。

### 7. Report adapter

为了让前端复用 `NodeStatusBar`，后端 `TaskReport` 应新增或替换为 FlowGram `IReport` 兼容结构：

```json
{
  "id": "taskID",
  "inputs": {},
  "outputs": {},
  "workflowStatus": {
    "status": "processing",
    "terminated": false,
    "startTime": 0,
    "endTime": 0,
    "timeCost": 0
  },
  "reports": {
    "nodeID": {
      "id": "nodeID",
      "status": "succeeded",
      "terminated": true,
      "startTime": 0,
      "endTime": 0,
      "timeCost": 0,
      "snapshots": [
        {
          "id": "snapshotID",
          "nodeID": "nodeID",
          "inputs": {},
          "outputs": {},
          "data": {},
          "branch": "else"
        }
      ]
    }
  },
  "messages": {
    "log": [],
    "info": [],
    "debug": [],
    "error": [],
    "warning": []
  }
}
```

当前 `ExecutionTrace` 只记录 summary，不记录完整 snapshot inputs/outputs。需要新增 snapshot 存储：

- nodeStart 记录 startTime。
- nodeSuccess 记录 inputs/outputs/branch/data。
- nodeFailed 记录 error。
- report 输出时将 Java 状态映射到 FlowGram `WorkflowStatus`：
  - `PENDING -> pending`
  - `RUNNING -> processing`
  - `SUCCESS -> succeeded`
  - `FAILED -> failed`

## devServer 测试函数

目标：开发时一键启动 Java Debug Server，并输出前端可用 serverConfig。

建议新增测试/工具函数：

- `flowgram-runtime-core/src/test/java/wang/minggen/flowgram/runtime/server/RuntimeDevServer.java`

行为：

- main 方法启动 `WorkflowRuntime.builder().debugServerEnabled(true).debugServerHost("127.0.0.1").debugServerPort(4000).debugServerContextPath("/api/runtime").build()`。
- 打印：
  - `Runtime dev server started: http://127.0.0.1:4000/api/runtime`
  - `Use flowgram-editor createRuntimePlugin({ mode: 'server', serverConfig: { domain: '127.0.0.1', port: 4000, protocol: 'http' } })`
- 阻塞进程，直到 Ctrl+C。

前端开发配置：

- 支持通过环境变量切换 runtime mode：
  - `RUNTIME_MODE=server`
  - `RUNTIME_SERVER_DOMAIN=127.0.0.1`
  - `RUNTIME_SERVER_PORT=4000`
- `use-editor-props.tsx` 根据 env 选择 browser/server。

## 测试计划

前端：

- `ts-check` 覆盖新增类型。
- HTTP headers/body/params 的字段配置和 object 引用模式切换不丢配置。
- HTTP object 引用模式只能选择 schema 为 object 的前序变量。
- HTTP 节点 body type 切换不丢数据。
- Code 节点默认 MagicScript 内容正确显示。
- MultiCondition 增删 branch 和 condition 后动态 port 更新。
- 全流程运行仍能打开 testrun 面板并渲染节点结果。
- 单节点运行弹窗能输入参数、发起请求、把结果渲染在当前节点。
- server mode 能正确解包 `{ success, data }`。

后端：

- `CodeNodeExecutor` 测试 MagicScript object 返回和 scalar 返回。
- `HttpNodeExecutor` 测试 headers、params、JSON body、timeout/retry、statusCode。
- `ConditionNodeExecutor` 测试 AND、OR、多 branch、else、各运算符。
- `WorkflowRuntime.runNode` 测试只执行目标节点，不执行上下游。
- Debug Server 测试 `/api/runtime/node/run`。
- TaskReport 测试返回 FlowGram `IReport` 兼容结构。

端到端：

- 启动 `RuntimeDevServer`。
- 前端切到 server mode。
- 在画布上运行：
  - 全流程 run。
  - HTTP 单节点 run。
  - Code 单节点 run。
  - MultiCondition 单节点 run。
- 确认节点上显示 inputs、outputs、branch、error。

## 实施顺序

1. 后端先补 FlowGram report adapter，让前端 server mode 能吃到 `IReport`。
2. 前端 server client 解包 `{ success, data }`，并补环境变量切换 server mode。
3. 后端补 schema adapter，使现有 HTTP/Code/Condition 前端数据能被 executor 正确读取。
4. 后端增强 HTTP/Code/Condition executor。
5. 后端新增 `runNode` 和 `/api/runtime/node/run`。
6. 前端新增 `nodeRun` client/service 方法。
7. 前端新增单节点运行按钮和弹窗。
8. 补 `RuntimeDevServer`。
9. 完成单元测试和端到端手测。

## 验收标准

- HTTP 节点可配置 method、url、headers、params、body、timeout、retry，并在后端真实执行。
- HTTP headers、params、body 可以按字段配置，也可以引用前序节点输出 object。
- HTTP object 引用模式遇到非 object 输入时给出明确校验或运行错误。
- Code 节点前端展示和后端执行均为 MagicScript。
- 条件分支可以配置多个 branch，每个 branch 可以配置多个 condition，并选择 AND/OR。
- 条件节点可以连出多个分支，运行时正确选择对应出度。
- 顶部 Test Run 可以运行整个 workflow。
- 每个可运行节点都有运行按钮。
- 运行按钮打开弹窗输入参数。
- 单节点运行只运行当前节点。
- 全流程和单节点运行结果都渲染在节点上。
- 前端 server mode 可以接入 Java Debug Server。
- dev server 测试函数可以启动本地后端接口。
- 前端默认使用服务端接口运行，可通过 `runtimeMode=browser` 或 public env 切回浏览器运行时。
- 内置 `/flow?type=log/view/edit&bizType=xxx&bizId=xxx&runId=xxx` 页面。
- 业务代码可通过 `registerFlowRuntime({ storage: { load, save } })` 注册自定义 load/save。
- `flowgram-runtime-core` Maven 构建可执行 `yarn build:prod` 并把 `flowgram-editor/dist` 打入 runtime jar 的标准静态资源路径 `META-INF/resources/flow`。
- `RuntimeDebugHttpServer` 可直接托管 `/flow` 和 `/flow/**`，开发时通过后端访问内置页面。
- `flowgram-runtime-bridge` 提供 `FlowRuntimeStaticResourceMapping.flowEditor()` 和 `RuntimeBridgeDevServer`，方便 Spring Boot 项目桥接 `/flow/**` 静态资源和 `/flow` index fallback。
- 条件配置显示“且/或”和中文分支名，不展示 IF/ELSE-IF。
- 组件标题可双击修改；右键菜单和节点面板尽量显示中文名称。

## 已知风险和处理

- 前后端数据结构不完全一致：通过后端 adapter 集中处理。
- Java report 与 FlowGram `IReport` 差异较大：需要新增 snapshot 存储，不建议只靠 logs/events 拼接。
- form-data/binary 的真实文件上传支持可能超过当前节点表单能力：建议一期支持 string/base64 或先禁用 binary。
- MagicScript 与 TypeScript 编辑器高亮不一致：一期可继续用文本/code editor，文案和默认脚本先切换，语法高亮二期优化。
- 单节点运行对引用变量的依赖不完整：弹窗输入应允许用户提供当前节点需要的上下文；后端不自动执行上游节点。
