package wang.minggen.flowgram.runtime.bridge;

import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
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
class FlowRuntimeBridgeBuilderExtensionTest {

  @Test
  void builderCanRegisterBusinessExecutorsAndComponentsForHostApplications() throws Exception {
    FlowRuntimeBridge bridge = FlowRuntimeBridge.builder()
        .registerExecutor(new UppercaseExecutor())
        .registerComponents(Arrays.asList(ComponentDefinition.builder()
            .type("uppercase")
            .category("biz")
            .title("Uppercase")
            .description("Business node")
            .build()))
        .build();

    bridge.saveCanvas(new BridgeCanvas("crm", "lead-flow", schema()));

    BridgeRunResult result = bridge.runCanvas(new BridgeRunRequest("crm", "lead-flow", singleton("name", "ada")));
    assertThat(result.getOutputs()).containsEntry("name", "ADA");
    assertThat(bridge.listComponents("biz")).extracting("type").containsExactly("uppercase");
  }

  @Test
  void builderCanRegisterComponentDefinitionAndExecutorTogether() throws Exception {
    FlowRuntimeBridge bridge = FlowRuntimeBridge.builder()
        .registerExtension(new UppercaseExtension())
        .build();

    bridge.saveCanvas(new BridgeCanvas("crm", "lead-flow", schema()));

    BridgeRunResult result = bridge.runCanvas(new BridgeRunRequest("crm", "lead-flow", singleton("name", "ada")));
    assertThat(result.getOutputs()).containsEntry("name", "ADA");
    assertThat(bridge.listComponents("biz")).extracting("type").containsExactly("uppercase");
  }

  private WorkflowSchema schema() {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowNodeSchema uppercase = node("uppercase_0", "uppercase");
    WorkflowNodeSchema end = node("end_0", "end");
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, uppercase, end));
    schema.setEdges(Arrays.asList(edge("start_0", "uppercase_0"), edge("uppercase_0", "end_0")));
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
    node.setData(new LinkedHashMap<String, Object>());
    return node;
  }

  private Map<String, Object> singleton(String key, Object value) {
    Map<String, Object> map = new LinkedHashMap<String, Object>();
    map.put(key, value);
    return map;
  }

  private static class UppercaseExecutor implements NodeExecutor {
    @Override
    public String type() {
      return "uppercase";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) {
      Map<String, Object> outputs = new LinkedHashMap<String, Object>();
      outputs.put("name", String.valueOf(context.getInputs().get("name")).toUpperCase());
      return new ExecutionResult(outputs);
    }
  }

  private static class UppercaseExtension implements ComponentExtension {
    @Override
    public ComponentDefinition definition() {
      return ComponentDefinition.builder()
          .type("uppercase")
          .category("biz")
          .title("Uppercase")
          .description("Business node")
          .build();
    }

    @Override
    public NodeExecutor executor() {
      return new UppercaseExecutor();
    }
  }
}
