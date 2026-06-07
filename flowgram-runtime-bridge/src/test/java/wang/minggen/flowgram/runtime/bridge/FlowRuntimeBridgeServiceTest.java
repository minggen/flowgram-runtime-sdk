package wang.minggen.flowgram.runtime.bridge;

import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FlowRuntimeBridgeServiceTest {

  @Test
  void savesLoadsRunsCanvasAndListsRegisteredComponents() throws Exception {
    FlowRuntimeBridge bridge = FlowRuntimeBridge.builder()
        .runtime(WorkflowRuntime.builder().build())
        .canvasRepository(new InMemoryCanvasRepository())
        .componentRegistry(new ComponentRegistry())
        .build();

    bridge.registerComponent(ComponentDefinition.builder()
        .type("llm")
        .category("ai")
        .title("LLM")
        .description("Mock LLM node")
        .config(singleton("mock", true))
        .build());

    BridgeCanvas canvas = new BridgeCanvas("chatbot", "demo-001", schema());
    bridge.saveCanvas(canvas);

    BridgeCanvas loaded = bridge.loadCanvas("chatbot", "demo-001");
    assertThat(loaded.getSchema().getNodes()).hasSize(2);

    Map<String, Object> inputs = new LinkedHashMap<String, Object>();
    inputs.put("name", "Ada");
    BridgeRunResult runResult = bridge.runCanvas(new BridgeRunRequest("chatbot", "demo-001", inputs));
    assertThat(runResult.getOutputs()).containsEntry("name", "Ada");
    assertThat(runResult.getTaskID()).isNotBlank();

    List<ComponentDefinition> components = bridge.listComponents("ai");
    assertThat(components).extracting("type").containsExactly("llm");
  }

  @Test
  void listsComponentsByCategoryAndBizType() {
    FlowRuntimeBridge bridge = FlowRuntimeBridge.builder()
        .componentRegistry(new ComponentRegistry())
        .registerComponents(Arrays.asList(
            ComponentDefinition.builder().type("http").category("base").title("HTTP 请求").build(),
            ComponentDefinition.builder().type("crmLead").category("biz").title("CRM 线索")
                .bizTypes(Arrays.asList("crm")).build(),
            ComponentDefinition.builder().type("erpOrder").category("biz").title("ERP 订单")
                .bizTypes(Arrays.asList("erp")).build()))
        .build();

    assertThat(bridge.listComponents(null, "crm"))
        .extracting(ComponentDefinition::getType)
        .containsExactly("http", "crmLead");
    assertThat(bridge.listComponents("biz", "crm"))
        .extracting(ComponentDefinition::getType)
        .containsExactly("crmLead");
  }

  private Map<String, Object> singleton(String key, Object value) {
    Map<String, Object> map = new LinkedHashMap<String, Object>();
    map.put(key, value);
    return map;
  }

  private WorkflowSchema schema() {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowNodeSchema end = node("end_0", "end");
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, end));
    schema.setEdges(Arrays.asList(edge("start_0", "end_0")));
    return schema;
  }

  private WorkflowEdgeSchema edge(String source, String target) {
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID(source);
    edge.setTargetNodeID(target);
    return edge;
  }

  private WorkflowNodeSchema node(String id, String type) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    return node;
  }
}
