package wang.minggen.flowgram.runtime.bridge;

import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class FlowRuntimeBridgeAdapterTest {

  @Test
  void adapterExposesControllerFriendlyCanvasRunAndComponentApis() throws Exception {
    FlowRuntimeProperties properties = new FlowRuntimeProperties();
    properties.setRunTimeoutMs(1000L);
    FlowRuntimeBridgeAdapter adapter = FlowRuntimeBridgeAdapter.fromProperties(properties);
    adapter.registerComponent(ComponentDefinition.builder()
        .type("llm")
        .category("ai")
        .title("LLM")
        .build());

    BridgeApiResponse<Void> saveResponse = adapter.saveCanvas(new BridgeCanvas("chatbot", "demo", schema()));
    assertThat(saveResponse.isSuccess()).isTrue();

    BridgeApiResponse<BridgeCanvas> loadResponse = adapter.loadCanvas("chatbot", "demo");
    assertThat(loadResponse.getData().getSchema().getNodes()).hasSize(2);

    BridgeApiResponse<java.util.List<BridgeCanvas>> canvasList =
        adapter.listCanvases(CanvasQuery.builder().bizType("chatbot").build());
    assertThat(canvasList.getData()).extracting(BridgeCanvas::getBizId).containsExactly("demo");
    assertThat(adapter.canvasHistory("chatbot", "demo").getData())
        .extracting(CanvasVersion::getVersion)
        .containsExactly("1");
    assertThat(adapter.loadCanvasVersion("chatbot", "demo", "1").getData().getBizId()).isEqualTo("demo");

    BridgeApiResponse<BridgeRunResult> runResponse =
        adapter.runCanvas(new BridgeRunRequest("chatbot", "demo", singleton("name", "Ada")));
    assertThat(runResponse.isSuccess()).isTrue();
    assertThat(runResponse.getData().getOutputs()).containsEntry("name", "Ada");

    BridgeApiResponse<java.util.List<ComponentDefinition>> components = adapter.listComponents("ai");
    assertThat(components.getData()).extracting("type").containsExactly("llm");
  }

  @Test
  void adapterListsComponentsByBizType() {
    FlowRuntimeBridgeAdapter adapter = new FlowRuntimeBridgeAdapter(FlowRuntimeBridge.builder()
        .registerComponents(Arrays.asList(
            ComponentDefinition.builder().type("http").category("base").title("HTTP 请求").build(),
            ComponentDefinition.builder().type("crmLead").category("biz").title("CRM 线索")
                .bizTypes(Arrays.asList("crm")).build(),
            ComponentDefinition.builder().type("erpOrder").category("biz").title("ERP 订单")
                .bizTypes(Arrays.asList("erp")).build()))
        .build());

    BridgeApiResponse<java.util.List<ComponentDefinition>> components = adapter.listComponents(null, "crm");

    assertThat(components.isSuccess()).isTrue();
    assertThat(components.getData()).extracting(ComponentDefinition::getType)
        .containsExactly("http", "crmLead");
  }

  @Test
  void inMemoryCanvasRepositorySeparatesKeysThatContainDelimiterCharacters() {
    InMemoryCanvasRepository repository = new InMemoryCanvasRepository();
    BridgeCanvas first = new BridgeCanvas("a:b", "c", schema());
    BridgeCanvas second = new BridgeCanvas("a", "b:c", schema());

    repository.save(first);
    repository.save(second);

    assertThat(repository.load("a:b", "c")).isNotSameAs(first);
    assertThat(repository.load("a:b", "c").getBizType()).isEqualTo(first.getBizType());
    assertThat(repository.load("a:b", "c").getBizId()).isEqualTo(first.getBizId());
    assertThat(repository.load("a", "b:c")).isNotSameAs(second);
    assertThat(repository.load("a", "b:c").getBizType()).isEqualTo(second.getBizType());
    assertThat(repository.load("a", "b:c").getBizId()).isEqualTo(second.getBizId());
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
