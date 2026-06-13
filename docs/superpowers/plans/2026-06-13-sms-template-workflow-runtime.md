# SmsAbilityTemplate Workflow Config Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在 `cn.iocoder.yudao.module.gateway.template.SmsAbilityTemplate` 里新增一种 `BizConfig` 的 Workflow 配置形态，第一期只让 `sms`、`valid`、`check/precheck` 在完成现有订单预处理后接入既有 FlowGram Workflow；同时在业务配置页用 iframe 打开既有 Flow 编辑页，并提供内置模板减少配置工作量。

**Architecture:** 不改 `system_sms_template`，不新增数据库字段，不改 `yudao-module-system`，不改 `yudao-framework`，也不迁移或新增 `flowgram-runtime-sdk` 模块。只在 `empty-framework/yudao-server` 增加 FlowGram 接入客户端、模板资源和订单 trace API；`BizConfig` 增加 `workflow` 子配置，`SmsAbilityTemplate` 在 `sms/valid/check` 三处识别配置、完成订单预处理后调用接入客户端。`query/callback` 暂不接 Workflow，保持当前逻辑。

**Tech Stack:** Spring Boot、Yudao/RuoYi 单体后端、MyBatis Plus、既有 FlowGram Runtime/Editor HTTP API、Vue 3、Vben Admin、Ant Design Vue、Vxe Table。

---

## Scope Correction

本计划明确排除：

- 不修改 `system_sms_template`。
- 不新增短信模板字段。
- 不修改 `yudao-module-system`。
- 不修改 `yudao-framework`，不新增 yudao framework starter。
- 不修改、不迁移、不新增 `flowgram-runtime-sdk` 模块。
- 不新增 `flowgram-yudao-spring-boot-starter` 或任何新的 SDK/starter 包。
- 不新增新的 `BizAbility` 模板来替代 `SmsAbilityTemplate`。
- 不改变 `BizAbilityContainer.getAbility(bizBaseInfoDO.getTemplate(), action)` 的主路由。
- 第一期不改 `query/callback` 的运行方式。

本计划只围绕：

- `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/SmsAbilityTemplate.java`
- `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/config/BizConfig.java`
- `empty-framework/yudao-server` 内的业务适配、订单日志与详情查询
- `admin-vben/apps/web-antd/src/views/biz/baseinfo`
- `admin-vben/apps/web-antd/src/views/biz/order`

## Current Code Facts

- `GatewayController.invoke()` 通过 `appId -> BizAppInfoDO.bizId -> BizBaseInfoDO.template/configData` 找到业务模板与业务配置。
- 当前短信业务模板是 `SmsAbilityTemplate.template() == "common"`。
- `SmsAbilityTemplate` 已有 `@BizAction(action = "check")`、`sms`、`valid`、`query`、`callback`；第一期只改 `check/sms/valid`。
- 每个 action 内部都从 `BizBaseInfoDO.configData` 解析 `BizConfig`，再按 URL、参数映射、动态类、回调等配置运行。
- 订单日志已经通过 `RecordDTO -> EventUtils.publishEvent -> EventConsumer -> BusinessLogger.log("RECORD", commonRecord)` 写为 record log。
- 订单扩展信息已经存到 `BizOrderDO.data` JSON，适合追加 `workflow` 运行元信息，无需新增字段。

## BizConfig Workflow Shape

在 `BizConfig` 里新增子配置：

```json
{
  "workflow": {
    "enabled": true,
    "templateCode": "sms-send-basic",
    "bizType": "sms-common",
    "bizId": "DXCL_SMS_V1",
    "timeoutMs": 30000,
    "saveRuntimeToOrder": true,
    "recordLog": true,
    "inputMappings": {
      "phone": "${phone}",
      "orderId": "${orderId}",
      "transId": "${transId}",
      "smsCode": "${smsCode}"
    },
    "outputMappings": {
      "success": "$.success",
      "code": "$.code",
      "message": "$.message",
      "response": "$.response",
      "orderId": "$.orderId",
      "outOrderId": "$.outOrderId",
      "status": "$.status",
      "extStatus": "$.extStatus",
      "data": "$.data"
    }
  }
}
```

字段约定：

- `enabled`: 是否启用 Workflow 配置形态。
- `templateCode`: 内置模板编码；新增 Workflow 配置时用于预置画布、输入输出映射和示例节点。
- `bizType`: FlowGram 画布业务类型，建议默认 `sms-common`。
- `bizId`: FlowGram 画布业务 ID，建议使用现有 `bizId` 或业务配置编码。
- `timeoutMs`: 本次 action 等待时间，未配置时走 runtime 默认。
- `saveRuntimeToOrder`: 是否把 `taskID/bizType/bizId` 写入订单 `data.workflow`。
- `recordLog`: 是否把 Workflow 输入、输出、taskID 追加到 record log。
- `inputMappings`: 可选输入映射；第一版可以先透传全量上下文，再逐步使用映射。
- `outputMappings`: 可选输出映射；第一版按默认输出协议解析。

## Order-First Execution Rule

Workflow 不负责订单生命周期的基础动作。`SmsAbilityTemplate` 仍然是订单生命周期边界：

- `sms`: 先执行现有黑名单、限流、重复订单判断、旧订单清理、`doInitOrder` 创建订单、默认参数组装；拿到 `BizOrderDO/orderId/phone/appId/bizId` 后再运行 Workflow。
- `valid`: 先按 `transId/orderId` 找到订单、校验验证码参数、切换到订单所属 `bizId` 的 `BizConfig`；拿到 `BizOrderDO` 后再运行 Workflow。
- `check/precheck`: 当前没有订单创建语义，只做请求上下文准备后运行 Workflow；`smsInner` 内部的 `preCheckSmsUrl` 形态也由同一套 precheck workflow 模板承接。
- `query`: 第一期保持当前逻辑，不走 Workflow。
- `callback`: 第一期保持当前逻辑，不走 Workflow。

因此 Workflow 内部主要做：基于订单对象和上下文提取参数、调用上游接口、返回状态/响应/扩展数据。Workflow 不需要重复创建订单，也不需要知道 `BizOrderService` 的细节。

## Workflow Input Contract

`SmsAbilityTemplate` 调用 Workflow 时统一输入。除 `check` 外，Workflow 输入必须优先带上已经由 `SmsAbilityTemplate` 处理好的订单对象：

```json
{
  "action": "sms",
  "appId": "A000001",
  "bizId": "BIZ_001",
  "template": "common",
  "phone": "13800138000",
  "orderId": "1234567890",
  "transId": "upstream_trans_id",
  "smsCode": "1234",
  "params": {},
  "order": {
    "id": 1001,
    "orderId": "1234567890",
    "outOrderId": "upstream_trans_id",
    "status": "INIT",
    "extStatus": "",
    "data": {}
  },
  "appInfo": {},
  "baseInfo": {},
  "context": {
    "traceId": "mdc-trace-id",
    "clientIp": "127.0.0.1"
  }
}
```

Action 语义：

- `check`: 前置校验，包含独立 `check` action 和 `sms` 内部 precheck 形态。
- `sms`: 基于已创建订单发短信或调用上游获取验证码。
- `valid`: 提交验证码。
- `query`: 第一期不接 Workflow。
- `callback`: 第一期不接 Workflow。

## Workflow Output Contract

Workflow 默认输出：

```json
{
  "success": true,
  "code": 0,
  "message": "ok",
  "response": {},
  "orderId": "1234567890",
  "outOrderId": "upstream_trans_id",
  "status": "SMS",
  "extStatus": "",
  "data": {}
}
```

后端转换规则：

- `success=true`: 返回 `CommonResult.success(response)`；若 `response` 为空，则返回完整输出。
- `success=false`: 返回 `CommonResult.error(code, message)`。
- 输出包含 `outOrderId/status/extStatus/data` 时，按现有 `BizOrderService` 更新订单；`orderId` 只用于兜底定位已有订单，不作为 Workflow 创建订单的指令。
- `taskID`、`workflow.bizType`、`workflow.bizId` 写入 `BizOrderDO.data.workflow`。
- `RecordDTO` 记录 action、请求输入、taskID、输出、异常。

## File Structure

### Integration-Only Boundary

- Do not modify: `pom.xml`
  - 不给当前仓库增加 FlowGram/Yudao SDK 模块。
- Do not create: `flowgram-yudao-spring-boot-starter/**`
  - 不新增 starter，不发布新 artifact。
- Do not modify: `flowgram-runtime-core/**`
  - 不迁移 runtime。
- Do not modify: `flowgram-runtime-bridge/**`
  - 不扩展 bridge 代码；本期按既有 FlowGram HTTP 能力接入。
- Do not modify: `flowgram-runtime-spring-boot-starter/**`
  - 不把 Yudao 接入能力沉到 runtime starter。

### Backend Files

- Modify: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/config/BizConfig.java`
  - 增加 `WorkflowConfig workflow` 与 `isWorkflowEnabled()`。
- Modify: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/SmsAbilityTemplate.java`
  - 在 `check/sms/valid` 入口识别 Workflow 配置，并委托运行；`query/callback` 不变。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramAccessProperties.java`
  - 配置既有 FlowGram runtime/editor 的地址、超时和 iframe base URL。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramAccessClient.java`
  - 通过 HTTP 接入既有 FlowGram runtime/editor API，提供 `runCanvas/loadCanvas/canvasState/logs`。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramRunRequest.java`
  - 接入层运行请求 DTO。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramRunResult.java`
  - 接入层运行结果 DTO。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramBuiltinTemplate.java`
  - 业务接入层内置模板定义。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramBuiltinTemplateRegistry.java`
  - 根据 `templateCode` 返回默认 workflow 配置与默认画布。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/WorkflowTemplateController.java`
  - 给前端提供内置模板列表和模板详情。
- Create: `empty-framework/yudao-server/src/main/resources/gateway/workflow/templates/sms-send-basic.json`
  - 内置“发送短信/获取验证码”画布模板。
- Create: `empty-framework/yudao-server/src/main/resources/gateway/workflow/templates/sms-valid-basic.json`
  - 内置“提交验证码”画布模板。
- Create: `empty-framework/yudao-server/src/main/resources/gateway/workflow/templates/sms-precheck-basic.json`
  - 内置“前置校验”画布模板。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/SmsWorkflowRunner.java`
  - 封装 FlowGram 运行、输出解析、日志记录。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/SmsWorkflowInputBuilder.java`
  - 从 `RequestContext/BizConfig/BizOrderDO` 构造 Workflow 输入。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/SmsWorkflowResult.java`
  - 标准化 Workflow 输出。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/WorkflowOrderTraceController.java`
  - 给订单页加载 Workflow 运行详情。
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/WorkflowOrderTraceRespVO.java`
  - 返回 `canvas/canvasState/logs/records/taskID`。

### Frontend Files

- Modify: `admin-vben/apps/web-antd/src/api/biz/baseInfo/index.ts`
  - `BaseInfo` 类型补 `template`，并增加 Flow 编辑保存相关 API。
- Modify: `admin-vben/apps/web-antd/src/views/biz/baseinfo/data.ts`
  - 在业务配置页增加 Workflow 配置入口，而不是短信模板页。
- Modify: `admin-vben/apps/web-antd/src/views/biz/baseinfo/modules/form.vue`
  - 对 `configData.workflow.enabled` 提供可视化开关和跳转 Flow 编辑。
- Create: `admin-vben/apps/web-antd/src/views/biz/flowgram/editor.vue`
  - 内置 Flow 编辑页，用 iframe 集成既有 FlowGram 编辑器，按 `bizType/bizId` 保存画布。
- Modify: `admin-vben/apps/web-antd/src/api/biz/order/index.ts`
  - 增加 `getWorkflowTrace(id)`。
- Modify: `admin-vben/apps/web-antd/src/views/biz/order/index.vue`
  - Workflow 订单点击查看详情时加载运行日志。
- Create: `admin-vben/apps/web-antd/src/views/biz/order/modules/WorkflowTraceDrawer.vue`
  - 画布 + 节点日志 + record log 展示。

## Implementation Tasks

### Task 1: Add BizConfig Workflow Shape

**Files:**
- Modify: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/config/BizConfig.java`
- Test: `empty-framework/yudao-server/src/test/java/cn/iocoder/yudao/module/gateway/template/config/BizConfigTest.java`

- [ ] Step 1: Write failing test for parsing workflow config.

```java
@Test
void parseWorkflowConfig() {
    String json = "{"
            + "\"workflow\":{\"enabled\":true,\"templateCode\":\"sms-send-basic\","
            + "\"bizType\":\"sms-common\",\"bizId\":\"DXCL_SMS_V1\",\"timeoutMs\":30000},"
            + "\"method\":\"GET\""
            + "}";
    BizConfig config = JSONObject.parseObject(json, BizConfig.class);
    assertThat(config.isWorkflowEnabled()).isTrue();
    assertThat(config.getWorkflow().getTemplateCode()).isEqualTo("sms-send-basic");
    assertThat(config.getWorkflow().getBizType()).isEqualTo("sms-common");
    assertThat(config.getWorkflow().getBizId()).isEqualTo("DXCL_SMS_V1");
    assertThat(config.getWorkflow().getTimeoutMs()).isEqualTo(30000L);
}
```

- [ ] Step 2: Run test and confirm it fails.

```bash
cd /Users/wang/IdeaProjects/flowgram-runtime-sdk/empty-framework
mvn -pl yudao-server -Dtest=BizConfigTest test
```

Expected: fail because `BizConfig.WorkflowConfig` or `isWorkflowEnabled()` does not exist.

- [ ] Step 3: Add `WorkflowConfig` nested class to `BizConfig`.

```java
private WorkflowConfig workflow;

public boolean isWorkflowEnabled() {
    return workflow != null && Boolean.TRUE.equals(workflow.getEnabled());
}

@Data
public static class WorkflowConfig implements Serializable {
    private Boolean enabled = false;
    private String templateCode = "sms-send-basic";
    private String bizType = "sms-common";
    private String bizId;
    private Long timeoutMs;
    private Boolean saveRuntimeToOrder = true;
    private Boolean recordLog = true;
    private Map<String, String> inputMappings = new HashMap<>();
    private Map<String, String> outputMappings = new HashMap<>();
}
```

- [ ] Step 4: Run test and confirm pass.

```bash
cd /Users/wang/IdeaProjects/flowgram-runtime-sdk/empty-framework
mvn -pl yudao-server -Dtest=BizConfigTest test
```

Expected: pass.

### Task 2: Add FlowGram Access Client In Yudao Server

**Files:**
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramAccessProperties.java`
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramAccessClient.java`
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramRunRequest.java`
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramRunResult.java`
- Test: `empty-framework/yudao-server/src/test/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramAccessClientTest.java`

- [ ] Step 1: Create access properties inside `yudao-server`; do not add Maven modules or dependencies to `flowgram-runtime-sdk`.

```java
@Data
@Component
@ConfigurationProperties(prefix = "gateway.workflow.flowgram")
public class FlowgramAccessProperties {
    private String runtimeBaseUrl;
    private String editorBaseUrl;
    private long connectTimeoutMs = 3000L;
    private long readTimeoutMs = 30000L;
}
```

- [ ] Step 2: Add environment config in the existing `yudao-server` application config.

```yaml
gateway:
  workflow:
    flowgram:
      runtime-base-url: http://127.0.0.1:8088
      editor-base-url: /flowgram/editor
      connect-timeout-ms: 3000
      read-timeout-ms: 30000
```

- [ ] Step 3: Create access-layer request DTO.

```java
@Data
public class FlowgramRunRequest {
    private String bizType;
    private String bizId;
    private Long timeoutMs;
    private Map<String, Object> inputs = new LinkedHashMap<>();
}
```

- [ ] Step 4: Create access-layer result DTO.

```java
@Data
public class FlowgramRunResult {
    private boolean success;
    private String taskID;
    private Integer code;
    private String message;
    private JSONObject output;
    private JSONObject raw;

    public static FlowgramRunResult failed(Integer code, String message) {
        FlowgramRunResult result = new FlowgramRunResult();
        result.setSuccess(false);
        result.setCode(code);
        result.setMessage(message);
        return result;
    }
}
```

- [ ] Step 5: Create `FlowgramAccessClient` to call the existing FlowGram runtime HTTP API.

```java
@Component
@RequiredArgsConstructor
public class FlowgramAccessClient {
    private final FlowgramAccessProperties properties;

    public FlowgramRunResult runCanvas(FlowgramRunRequest request) {
        JSONObject body = new JSONObject()
                .fluentPut("bizType", request.getBizType())
                .fluentPut("bizId", request.getBizId())
                .fluentPut("inputs", request.getInputs())
                .fluentPut("timeoutMs", request.getTimeoutMs());
        JSONObject raw = postJson("/api/runtime/canvas/run", body);
        FlowgramRunResult result = new FlowgramRunResult();
        result.setRaw(raw);
        result.setSuccess(raw.getBooleanValue("success"));
        result.setTaskID(raw.getString("taskID"));
        result.setCode(raw.getInteger("code"));
        result.setMessage(raw.getString("message"));
        result.setOutput(raw.getJSONObject("data"));
        return result;
    }

    public JSONObject loadCanvas(String bizType, String bizId) {
        return getJson("/api/runtime/canvas?bizType=" + URLUtil.encode(bizType)
                + "&bizId=" + URLUtil.encode(bizId));
    }

    public JSONObject canvasState(String taskID, long sinceVersion) {
        return getJson("/api/runtime/canvas-state?taskID=" + URLUtil.encode(taskID)
                + "&sinceVersion=" + sinceVersion);
    }

    public JSONArray logs(String taskID, long sinceSequence) {
        JSONObject response = getJson("/api/runtime/logs?taskID=" + URLUtil.encode(taskID)
                + "&sinceSequence=" + sinceSequence);
        return response.getJSONArray("data");
    }
}
```

- [ ] Step 6: Write tests with mocked HTTP response or a local mock server, covering success and failed runtime response.

```java
@Test
void runCanvasShouldConvertRuntimeResponse() {
    mockRuntime.enqueueJson(new JSONObject()
            .fluentPut("success", true)
            .fluentPut("taskID", "task-1")
            .fluentPut("data", new JSONObject().fluentPut("success", true)));
    FlowgramRunRequest request = new FlowgramRunRequest();
    request.setBizType("sms-common");
    request.setBizId("DXCL_SMS_V1");
    request.setInputs(Collections.singletonMap("action", "sms"));
    FlowgramRunResult result = client.runCanvas(request);
    assertThat(result.isSuccess()).isTrue();
    assertThat(result.getTaskID()).isEqualTo("task-1");
}
```

- [ ] Step 7: Run access client tests.

```bash
cd /Users/wang/IdeaProjects/flowgram-runtime-sdk/empty-framework
mvn -pl yudao-server -Dtest=FlowgramAccessClientTest test
```

Expected: pass.

### Task 3: Add Built-in Workflow Templates In Yudao Server

**Files:**
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramBuiltinTemplate.java`
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramBuiltinTemplateRegistry.java`
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/WorkflowTemplateController.java`
- Create: `empty-framework/yudao-server/src/main/resources/gateway/workflow/templates/sms-send-basic.json`
- Create: `empty-framework/yudao-server/src/main/resources/gateway/workflow/templates/sms-valid-basic.json`
- Create: `empty-framework/yudao-server/src/main/resources/gateway/workflow/templates/sms-precheck-basic.json`
- Test: `empty-framework/yudao-server/src/test/java/cn/iocoder/yudao/module/gateway/template/workflow/FlowgramBuiltinTemplateRegistryTest.java`

- [ ] Step 1: Create template definition class.

```java
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FlowgramBuiltinTemplate {
    private String code;
    private String name;
    private String action;
    private String description;
    private Map<String, Object> defaultWorkflowConfig;
    private Map<String, Object> canvasSchema;
}
```

- [ ] Step 2: Create registry with three built-ins.

```java
public class FlowgramBuiltinTemplateRegistry {
    private final Map<String, FlowgramBuiltinTemplate> templates = new LinkedHashMap<>();

    public FlowgramBuiltinTemplateRegistry() {
        register(load("sms-send-basic", "发送短信", "sms", "gateway/workflow/templates/sms-send-basic.json"));
        register(load("sms-valid-basic", "提交验证码", "valid", "gateway/workflow/templates/sms-valid-basic.json"));
        register(load("sms-precheck-basic", "前置校验", "check", "gateway/workflow/templates/sms-precheck-basic.json"));
    }

    public FlowgramBuiltinTemplate get(String code) {
        return templates.get(code);
    }

    public Collection<FlowgramBuiltinTemplate> list() {
        return templates.values();
    }
}
```

- [ ] Step 3: Template JSON must include default `workflow` config and canvas schema. Every built-in template starts with an `action-router` node so the workflow itself can judge whether the current run is `sms`, `valid`, or `check/precheck` before calling upstream logic. The minimum `sms-send-basic` shape:

```json
{
  "workflowConfig": {
    "enabled": true,
    "templateCode": "sms-send-basic",
    "bizType": "sms-common",
    "timeoutMs": 30000,
    "saveRuntimeToOrder": true,
    "recordLog": true,
    "inputMappings": {
      "phone": "${order.phone}",
      "orderId": "${order.orderId}",
      "params": "${preparedParams}"
    }
  },
  "canvas": {
    "nodes": [
      { "id": "start", "type": "start" },
      {
        "id": "action-router",
        "type": "switch",
        "data": {
          "expression": "${action}",
          "cases": [
            { "value": "sms", "target": "http-send" }
          ],
          "defaultTarget": "unsupported-action"
        }
      },
      { "id": "http-send", "type": "http" },
      {
        "id": "unsupported-action",
        "type": "output",
        "data": {
          "success": false,
          "code": -400,
          "message": "unsupported workflow action"
        }
      },
      { "id": "end", "type": "end" }
    ],
    "edges": [
      { "sourceNodeID": "start", "targetNodeID": "action-router" },
      { "sourceNodeID": "action-router", "targetNodeID": "http-send", "condition": "sms" },
      { "sourceNodeID": "action-router", "targetNodeID": "unsupported-action", "condition": "default" },
      { "sourceNodeID": "http-send", "targetNodeID": "end" },
      { "sourceNodeID": "unsupported-action", "targetNodeID": "end" }
    ]
  }
}
```

`sms-valid-basic` and `sms-precheck-basic` use the same first `action-router` shape, but route `valid` to the submit-code node and `check`/`precheck` to the precheck node.

- [ ] Step 4: Add backend template endpoint for the business config page.

```java
@RestController
@RequestMapping("/gateway/workflow-template")
@RequiredArgsConstructor
public class WorkflowTemplateController {
    private final FlowgramBuiltinTemplateRegistry registry;

    @GetMapping("/list")
    public CommonResult<Collection<FlowgramBuiltinTemplate>> list() {
        return CommonResult.success(registry.list());
    }

    @GetMapping("/{code}")
    public CommonResult<FlowgramBuiltinTemplate> get(@PathVariable String code) {
        return CommonResult.success(registry.get(code));
    }
}
```

- [ ] Step 5: Add registry tests.

```java
@Test
void shouldLoadDefaultTemplates() {
    FlowgramBuiltinTemplateRegistry registry = new FlowgramBuiltinTemplateRegistry();
    assertThat(registry.get("sms-send-basic")).isNotNull();
    assertThat(registry.get("sms-valid-basic")).isNotNull();
    assertThat(registry.get("sms-precheck-basic")).isNotNull();
}
```

- [ ] Step 6: Run template registry tests.

```bash
cd /Users/wang/IdeaProjects/flowgram-runtime-sdk/empty-framework
mvn -pl yudao-server -Dtest=FlowgramBuiltinTemplateRegistryTest test
```

Expected: pass.

### Task 4: Build Workflow Runner

**Files:**
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/SmsWorkflowResult.java`
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/SmsWorkflowInputBuilder.java`
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/SmsWorkflowRunner.java`
- Test: `empty-framework/yudao-server/src/test/java/cn/iocoder/yudao/module/gateway/template/workflow/SmsWorkflowRunnerTest.java`

- [ ] Step 1: Create `SmsWorkflowResult`.

```java
@Data
public class SmsWorkflowResult {
    private boolean success;
    private Integer code;
    private String message;
    private JSONObject response;
    private String orderId;
    private String outOrderId;
    private String status;
    private String extStatus;
    private JSONObject data;
    private String taskID;
    private JSONObject raw;
}
```

- [ ] Step 2: Create `SmsWorkflowInputBuilder` to assemble input map.

```java
public Map<String, Object> build(String action, RequestContext context, BizConfig config,
                                 BizOrderDO order, Map<String, ?> preparedParams) {
    Map<String, Object> input = new HashMap<>();
    input.put("action", action);
    input.put("appId", context.getAppId());
    input.put("bizId", context.getAppInfoDO() == null ? null : context.getAppInfoDO().getBizId());
    input.put("phone", context.getPhone());
    input.put("params", context.getExt());
    input.put("preparedParams", preparedParams);
    input.put("order", order);
    input.put("context", new JSONObject().fluentPut("traceId", MDC.get("traceId")));
    return input;
}
```

- [ ] Step 3: Create `SmsWorkflowRunner.run` method using `FlowgramAccessClient`; do not depend on FlowGram runtime classes directly.

```java
public SmsWorkflowResult run(String action, RequestContext context, BizConfig config,
                             BizOrderDO order, Map<String, ?> preparedParams) {
    BizConfig.WorkflowConfig workflow = config.getWorkflow();
    Map<String, Object> inputs = inputBuilder.build(action, context, config, order, preparedParams);
    FlowgramRunRequest request = new FlowgramRunRequest();
    request.setBizType(workflow.getBizType());
    request.setBizId(workflow.getBizId());
    request.setTimeoutMs(workflow.getTimeoutMs());
    request.setInputs(inputs);
    FlowgramRunResult response = flowgramAccessClient.runCanvas(request);
    if (!response.isSuccess()) {
        SmsWorkflowResult result = new SmsWorkflowResult();
        result.setSuccess(false);
        result.setCode(-200);
        result.setMessage(response.getMessage());
        return result;
    }
    return convert(response);
}
```

- [ ] Step 4: Write tests with mocked `FlowgramAccessClient` covering success and failure.

```java
@Test
void runSmsWorkflowSuccess() {
    FlowgramRunResult flowgramResult = new FlowgramRunResult();
    flowgramResult.setSuccess(true);
    flowgramResult.setTaskID("task-1");
    flowgramResult.setOutput(new JSONObject().fluentPut("success", true)
            .fluentPut("response", new JSONObject().fluentPut("orderId", "O1")));
    when(flowgramAccessClient.runCanvas(any())).thenReturn(flowgramResult);
    SmsWorkflowResult result = runner.run("sms", context, config, order, preparedParams);
    assertThat(result.isSuccess()).isTrue();
    assertThat(result.getTaskID()).isEqualTo("task-1");
}
```

- [ ] Step 5: Run runner tests.

```bash
cd /Users/wang/IdeaProjects/flowgram-runtime-sdk/empty-framework
mvn -pl yudao-server -Dtest=SmsWorkflowRunnerTest test
```

Expected: pass.

### Task 5: Branch SmsAbilityTemplate Phase-1 Actions

**Files:**
- Modify: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/SmsAbilityTemplate.java`
- Test: `empty-framework/yudao-server/src/test/java/cn/iocoder/yudao/module/gateway/template/SmsAbilityTemplateWorkflowTest.java`

- [ ] Step 1: Inject `SmsWorkflowRunner` into `SmsAbilityTemplate`.

```java
@Resource
private SmsWorkflowRunner smsWorkflowRunner;
```

- [ ] Step 2: Add private helper.

```java
private boolean isWorkflow(BizConfig bizConfig) {
    return bizConfig != null && bizConfig.isWorkflowEnabled();
}
```

- [ ] Step 3: In `check(RequestContext requestContext)`, after parsing `bizConfig` and building request params, branch before legacy `HttpUtils.request`.

```java
if (isWorkflow(bizConfig)) {
    return workflowAction("check", requestContext, bizConfig, null, params);
}
```

- [ ] Step 4: In `smsInner(RequestContext requestContext)`, keep existing blacklists, limit checks, duplicate order checks, order initialization, and `params/body` preparation. Branch only after `BizOrderDO` exists or `id/orderId` has been created, immediately before the legacy upstream SMS request.

```java
if (isWorkflow(bizConfig)) {
    BizOrderDO workflowOrder = bizOrderService.getOrder(id);
    if (workflowOrder == null) {
        workflowOrder = BizOrderDO.builder()
                .id(id)
                .orderId(orderId)
                .appId(appId)
                .bizId(appInfoDO.getBizId())
                .phone(phone)
                .status(OrderStatus.INIT.getLabel())
                .data(ext.toJSONString())
                .build();
    }
    params.putAll(requestContext.resolveExt());
    return workflowAction("sms", requestContext, bizConfig, workflowOrder, params);
}
```

- [ ] Step 5: In `valid(RequestContext requestContext)`, keep existing `transId/orderId` order lookup, SMS code validation, order business config resolution, and `paramsMap` construction. Branch only after final `bizConfig` and `bizOrderDO` are known, before `preValidRequest` and legacy upstream valid request.

```java
if (isWorkflow(bizConfig)) {
    return workflowAction("valid", requestContext, bizConfig, bizOrderDO, paramsMap);
}
```

- [ ] Step 6: Leave `query(RequestContext requestContext)` unchanged in phase 1. Add a regression test confirming query still returns the existing legacy response shape even when `configData.workflow.enabled=true`.

```java
verify(smsWorkflowRunner, never()).run(eq("query"), any(), any(), any(), any());
```

- [ ] Step 7: Leave `callback(RequestContext requestContext)` unchanged in phase 1. Add a regression test confirming callback still uses existing order lookup, success/reduce, and notify handling.

```java
verify(smsWorkflowRunner, never()).run(eq("callback"), any(), any(), any(), any());
```

- [ ] Step 8: Implement `workflowAction`.

```java
private Object workflowAction(String action, RequestContext requestContext, BizConfig bizConfig,
                              BizOrderDO order, Map<String, ?> preparedParams) {
    RecordDTO recordDTO = RecordDTO.start(resolveBizLogId(requestContext, order), "Workflow-" + action)
            .appendJson("请求参数", requestContext.getExt())
            .appendJson("订单", order)
            .appendJson("预处理参数", preparedParams)
            .appendJson("workflow", bizConfig.getWorkflow());
    try {
        SmsWorkflowResult result = smsWorkflowRunner.run(action, requestContext, bizConfig, order, preparedParams);
        recordDTO.appendString("taskID", result.getTaskID()).appendJson("返回参数", result.getRaw());
        applyWorkflowOrderResult(order, result, bizConfig);
        if (result.isSuccess()) {
            recordDTO.ok();
            return CommonResult.success(result.getResponse() == null ? result.getRaw() : result.getResponse());
        }
        recordDTO.fail();
        return CommonResult.error(result.getCode() == null ? -200 : result.getCode(), result.getMessage());
    } catch (Exception e) {
        recordDTO.appendString("系统异常", e.getMessage());
        recordDTO.fail();
        return CommonResult.error(-200, "系统异常");
    } finally {
        EventUtils.publishEvent(recordDTO);
    }
}
```

- [ ] Step 9: Add unit tests confirming legacy path is untouched when `workflow.enabled` is absent; `check/sms/valid` call the runner only after their expected preprocessing; `query/callback` never call the runner in phase 1.

```bash
cd /Users/wang/IdeaProjects/flowgram-runtime-sdk/empty-framework
mvn -pl yudao-server -Dtest=SmsAbilityTemplateWorkflowTest test
```

Expected: pass.

### Task 6: Persist Workflow Runtime Metadata In Existing Order Data

**Files:**
- Modify: `SmsAbilityTemplate.java`
- Test: `SmsAbilityTemplateWorkflowTest.java`

- [ ] Step 1: Implement `applyWorkflowOrderResult`.

```java
private void applyWorkflowOrderResult(BizOrderDO order, SmsWorkflowResult result, BizConfig config) {
    if (order == null || result == null) {
        return;
    }
    JSONObject data = order.resolveData();
    JSONObject workflow = data.getJSONObject("workflow");
    if (workflow == null) {
        workflow = new JSONObject();
    }
    workflow.put("enabled", true);
    workflow.put("taskID", result.getTaskID());
    workflow.put("bizType", config.getWorkflow().getBizType());
    workflow.put("bizId", config.getWorkflow().getBizId());
    data.put("workflow", workflow);

    BizOrderSaveReqVO update = BeanUtils.toBean(order, BizOrderSaveReqVO.class);
    update.setData(data.toJSONString());
    if (StringUtils.isNotBlank(result.getOutOrderId())) {
        update.setOutOrderId(result.getOutOrderId());
    }
    if (StringUtils.isNotBlank(result.getStatus())) {
        update.setStatus(result.getStatus());
    }
    if (StringUtils.isNotBlank(result.getExtStatus())) {
        update.setExtStatus(result.getExtStatus());
    }
    bizOrderService.updateOrder(update);
}
```

- [ ] Step 2: Never create an order from Workflow output. If `order` is null, skip order metadata persistence and keep the response/logs; `sms/valid` callers should pass a resolved `BizOrderDO` after their existing preprocessing, while `check/precheck` can run without an order.

```java
if (order == null) {
    log.info("workflow result has no resolved order, skip order metadata persistence: {}", result.getTaskID());
    return;
}
applyWorkflowOrderResult(order, result, bizConfig);
```

- [ ] Step 3: Test that `data.workflow.taskID` is added without database schema change when a resolved order is passed, and is skipped when order is null.

Expected: order `data` JSON contains `workflow.taskID`.

### Task 7: Workflow Order Trace API

**Files:**
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/WorkflowOrderTraceController.java`
- Create: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/gateway/template/workflow/WorkflowOrderTraceRespVO.java`
- Modify: `empty-framework/yudao-server/src/main/java/cn/iocoder/yudao/module/biz/controller/admin/commonrecord/CommonRecordController.java` only if existing `/biz/common-record/page` cannot query by order/task.

- [ ] Step 1: Create response VO.

```java
@Data
public class WorkflowOrderTraceRespVO {
    private String taskID;
    private String bizType;
    private String bizId;
    private Object canvas;
    private Object canvasState;
    private Object logs;
    private Object records;
    private Boolean runtimeLogsExpired = false;
}
```

- [ ] Step 2: Add controller endpoint `GET /biz/order/{id}/workflow-trace`.

```java
@GetMapping("/biz/order/{id}/workflow-trace")
public CommonResult<WorkflowOrderTraceRespVO> trace(@PathVariable Long id) {
    BizOrderDO order = bizOrderService.getOrder(id);
    JSONObject workflow = order.resolveData().getJSONObject("workflow");
    WorkflowOrderTraceRespVO resp = new WorkflowOrderTraceRespVO();
    resp.setTaskID(workflow.getString("taskID"));
    resp.setBizType(workflow.getString("bizType"));
    resp.setBizId(workflow.getString("bizId"));
    resp.setCanvas(flowgramAccessClient.loadCanvas(resp.getBizType(), resp.getBizId()));
    resp.setCanvasState(flowgramAccessClient.canvasState(resp.getTaskID(), -1L));
    resp.setLogs(flowgramAccessClient.logs(resp.getTaskID(), -1L));
    return success(resp);
}
```

- [ ] Step 3: `WorkflowOrderTraceController` reads runtime logs through `FlowgramAccessClient`; if the existing FlowGram deployment does not expose `logs/canvasState`, return `runtimeLogsExpired=true` and still include record logs. Do not change `flowgram-runtime-sdk` for this plan.

- [ ] Step 4: Add fallback: if runtime logs are missing because `MemoryRuntimeStore` restarted, return `runtimeLogsExpired=true` and still include record logs from common record search.

Acceptance:
- Existing order table remains unchanged.
- API returns canvas/runtime logs when present and record logs as fallback.

### Task 8: Business Config UI For Workflow

**Files:**
- Modify: `admin-vben/apps/web-antd/src/api/biz/baseInfo/index.ts`
- Modify: `admin-vben/apps/web-antd/src/views/biz/baseinfo/data.ts`
- Modify: `admin-vben/apps/web-antd/src/views/biz/baseinfo/modules/form.vue`
- Create: `admin-vben/apps/web-antd/src/views/biz/baseinfo/modules/workflow-config.ts`

- [ ] Step 1: Add `template?: string` to `BaseInfoApi.BaseInfo`.

```ts
export interface BaseInfo {
  id: number;
  bizId?: string;
  name?: string;
  template?: string;
  configData: string;
  appConfigSchema: string;
}
```

- [ ] Step 2: In baseinfo form, keep raw `configData` textarea, but add a built-in template selector and buttons:

```vue
<Select
  v-model:value="workflowTemplateCode"
  :options="workflowTemplateOptions"
  placeholder="选择 Workflow 模板"
/>
<Button @click="enableWorkflowConfig">启用 Workflow</Button>
<Button @click="openWorkflowEditor">可视化配置</Button>
```

- [ ] Step 3: Add built-in template options in `workflow-config.ts`. These options mirror the backend template endpoint so users do not start from blank JSON.

```ts
export const workflowTemplateOptions = [
  { label: '发送短信/获取验证码', value: 'sms-send-basic' },
  { label: '提交验证码', value: 'sms-valid-basic' },
  { label: '前置校验', value: 'sms-precheck-basic' },
];

export const workflowTemplateDefaults: Record<string, any> = {
  'sms-send-basic': {
    enabled: true,
    templateCode: 'sms-send-basic',
    bizType: 'sms-common',
    timeoutMs: 30000,
    saveRuntimeToOrder: true,
    recordLog: true,
    inputMappings: {
      phone: '${order.phone}',
      orderId: '${order.orderId}',
      params: '${preparedParams}',
    },
  },
  'sms-valid-basic': {
    enabled: true,
    templateCode: 'sms-valid-basic',
    bizType: 'sms-common',
    timeoutMs: 30000,
    saveRuntimeToOrder: true,
    recordLog: true,
    inputMappings: {
      phone: '${order.phone}',
      orderId: '${order.orderId}',
      transId: '${preparedParams.transId}',
      smsCode: '${preparedParams.smsCode}',
    },
  },
  'sms-precheck-basic': {
    enabled: true,
    templateCode: 'sms-precheck-basic',
    bizType: 'sms-common',
    timeoutMs: 30000,
    saveRuntimeToOrder: false,
    recordLog: true,
    inputMappings: {
      phone: '${phone}',
      params: '${preparedParams}',
    },
  },
};
```

- [ ] Step 4: Implement `enableWorkflowConfig` to merge selected template defaults into current JSON.

```ts
function enableWorkflowConfig() {
  const config = parseConfigData();
  const selected = workflowTemplateCode.value || 'sms-send-basic';
  const defaults = workflowTemplateDefaults[selected];
  config.workflow = {
    ...defaults,
    ...config.workflow,
    templateCode: selected,
    bizId: config.workflow?.bizId || formData.value?.bizId,
  };
  formApi.setFieldValue('configData', JSON.stringify(config, null, 2));
}
```

- [ ] Step 5: Implement `openWorkflowEditor` to route to `/biz/flowgram/editor?bizType=${workflow.bizType}&bizId=${workflow.bizId}&templateCode=${workflow.templateCode}`. If no canvas exists, the iframe-hosted editor should ask `yudao-server` for `/gateway/workflow-template/{templateCode}` and initialize the canvas.

Acceptance:
- 用户在业务配置页可一键把当前 `BizConfig` 改为 Workflow 配置形态。
- 用户可以从三种内置模板开始，而不是手写完整 workflow 配置。
- 用户点击“可视化配置”后进入内置 iframe Flow 编辑页。
- 没有任何系统短信模板 UI 改动。

### Task 9: Flow Editor Page With Iframe Integration

**Files:**
- Create: `admin-vben/apps/web-antd/src/views/biz/flowgram/editor.vue`
- Modify: frontend route file that registers business routes.

- [ ] Step 1: Do not add direct FlowGram canvas save/load APIs to the Vben app. Keep editing and saving inside the iframe-hosted FlowGram editor; the Vben page is only a shell that passes `bizType/bizId`.

```ts
// editor.vue owns only iframe URL generation.
```

- [ ] Step 2: Create editor page that reads `bizType/bizId/templateCode` query params and renders an iframe. Do not directly mount the FlowGram React editor inside the Vben Vue app.

```ts
const route = useRoute();
const bizType = computed(() => String(route.query.bizType || 'sms-common'));
const bizId = computed(() => String(route.query.bizId || ''));
const templateCode = computed(() => String(route.query.templateCode || 'sms-send-basic'));
const iframeSrc = computed(() => {
  const params = new URLSearchParams({
    bizType: bizType.value,
    bizId: bizId.value,
    templateCode: templateCode.value,
    embedded: '1',
  });
  return `/flowgram/editor?${params.toString()}`;
});
```

- [ ] Step 3: Implement the Vue page as a full-height iframe shell.

```vue
<template>
  <Page auto-content-height>
    <iframe class="flowgram-editor-frame" :src="iframeSrc" />
  </Page>
</template>

<style scoped>
.flowgram-editor-frame {
  width: 100%;
  height: calc(100vh - 96px);
  border: 0;
}
</style>
```

- [ ] Step 4: If save status needs to return to the parent page, use `window.postMessage` from the iframe and listen in `editor.vue`; keep canvas editing inside the iframe.

Acceptance:
- From business config page, user opens an internal Vben route that iframe-embeds the existing FlowGram editor.
- The iframe URL carries `bizType/bizId/templateCode`, and the FlowGram editor saves canvas for that pair; when no canvas exists, it initializes from the built-in template.

### Task 10: Workflow Order Detail UI

**Files:**
- Modify: `admin-vben/apps/web-antd/src/api/biz/order/index.ts`
- Modify: `admin-vben/apps/web-antd/src/views/biz/order/index.vue`
- Modify: `admin-vben/apps/web-antd/src/views/biz/order/data.ts`
- Create: `admin-vben/apps/web-antd/src/views/biz/order/modules/WorkflowTraceDrawer.vue`

- [ ] Step 1: Add API.

```ts
export function getWorkflowTrace(id: number) {
  return requestClient.get(`/biz/order/${id}/workflow-trace`);
}
```

- [ ] Step 2: Detect Workflow order by parsing `row.data.workflow.enabled === true`.

```ts
function isWorkflowOrder(row: OrderApi.Order) {
  try {
    return JSON.parse(row.data || '{}')?.workflow?.enabled === true;
  } catch {
    return false;
  }
}
```

- [ ] Step 3: Add “流程详情” action only for workflow orders.
- [ ] Step 4: Drawer renders Flow canvas state, runtime logs, and existing `RequestTimeline` record logs.

Acceptance:
- Workflow 订单可点击查看画布运行详情。
- 非 Workflow 订单继续走当前请求记录 Drawer。

### Task 11: Verification

**Backend commands:**

```bash
cd /Users/wang/IdeaProjects/flowgram-runtime-sdk/empty-framework
mvn -pl yudao-server -am -DskipTests compile
mvn -pl yudao-server -Dtest=BizConfigTest,FlowgramAccessClientTest,FlowgramBuiltinTemplateRegistryTest,SmsWorkflowRunnerTest,SmsAbilityTemplateWorkflowTest test
```

**Frontend commands:**

```bash
cd /Users/wang/IdeaProjects/flowgram-runtime-sdk/admin-vben
pnpm lint
pnpm --filter @vben/web-antd build
```

**Manual scenarios:**

- `configData` 不带 `workflow`：调用 `sms/valid/check/query/callback`，行为与当前完全一致。
- `configData.workflow.enabled=true`：调用 `sms`，先完成当前 `SmsAbilityTemplate` 里的限流、重复判断和订单初始化，再携带订单对象进入 FlowGram Workflow。
- Workflow 内部根据 `action` 分支处理短信、验证码提交、前置校验。
- `valid` action 先定位已有订单，再把订单对象和验证码参数传给 Workflow。
- `check/precheck` 能使用 `sms-precheck-basic` 模板运行。
- `query/callback` 即使配置了 `workflow.enabled=true`，第一期也保持当前 legacy 逻辑。
- 业务配置页选择 `sms-send-basic/sms-valid-basic/sms-precheck-basic` 后能自动生成 `configData.workflow`。
- iframe 编辑器在无画布时根据 `templateCode` 初始化默认画布。
- record log 中能看到 `Workflow-sms`、`Workflow-valid`、taskID、输入、输出。
- 订单 `data.workflow.taskID` 被写入，无新增数据库字段。
- 订单页 Workflow 订单能打开流程详情并回放运行日志。

## Suggested Commit Order

1. `feat: add flowgram access client to gateway`
2. `feat: add builtin sms workflow templates`
3. `feat: add workflow shape to biz config`
4. `feat: run sms valid precheck via workflow`
5. `feat: expose workflow order trace`
6. `feat: add workflow template entry to baseinfo`
7. `feat: add workflow order trace drawer`
