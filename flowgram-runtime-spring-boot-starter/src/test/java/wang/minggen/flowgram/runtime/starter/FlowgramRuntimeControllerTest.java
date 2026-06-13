package wang.minggen.flowgram.runtime.starter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import wang.minggen.flowgram.runtime.bridge.BridgeApiResponse;
import wang.minggen.flowgram.runtime.bridge.BridgeCanvas;
import wang.minggen.flowgram.runtime.bridge.BridgeRunRequest;
import wang.minggen.flowgram.runtime.bridge.BridgeRunResult;
import wang.minggen.flowgram.runtime.bridge.ComponentDefinition;
import wang.minggen.flowgram.runtime.domain.validation.ValidationResult;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class FlowgramRuntimeControllerTest {
  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(FlowgramRuntimeAutoConfiguration.class));

  @Test
  void componentsCanvasAndTaskEndpointsWorkWithMemoryDefaults() {
    contextRunner
        .withBean(ComponentDefinition.class, () -> ComponentDefinition.builder()
            .type("http")
            .category("base")
            .title("HTTP 请求")
            .build())
        .run(context -> {
          FlowgramRuntimeController controller = context.getBean(FlowgramRuntimeController.class);

          assertThat(controller.components("base", null).getData())
              .extracting(ComponentDefinition::getType)
              .containsExactly("http");

          BridgeApiResponse<Void> save = controller.saveCanvas(new BridgeCanvas("demo", "flow-1", schema()));
          assertThat(save.isSuccess()).isTrue();
          assertThat(controller.listCanvases("demo", null, null).getData())
              .extracting(BridgeCanvas::getBizId)
              .containsExactly("flow-1");

          BridgeApiResponse<BridgeRunResult> run = controller.runTask(
              new BridgeRunRequest("demo", "flow-1", singleton("name", "Ada")));
          assertThat(run.isSuccess()).as(run.getCode() + ": " + run.getMessage()).isTrue();
          assertThat(run.getData().getOutputs()).containsEntry("name", "Ada");

          String taskID = run.getData().getTaskID();
          assertThat(controller.taskResult(taskID).getData()).containsEntry("name", "Ada");
          assertThat(controller.taskReport(taskID, -1L, -1L).getData().getWorkflowStatus())
              .containsEntry("status", "succeeded");
          assertThat(controller.taskLogs(taskID, -1L).getData()).isNotEmpty();
          assertThat(controller.taskEvents(taskID, -1L).getData()).isNotEmpty();
          assertThat(controller.taskCanvasState(taskID, -1L).getData().getNodes()).isNotEmpty();
        });
  }

  @Test
  void embeddedRuntimeEndpointsAcceptEditorSchema() {
    contextRunner.run(context -> {
      FlowgramEmbeddedRuntimeController controller = context.getBean(FlowgramEmbeddedRuntimeController.class);
      WorkflowSchema schema = schema();
      schema.setNodes(new ArrayList<WorkflowNodeSchema>(schema.getNodes()));
      schema.getNodes().add(node("comment_0", "comment"));
      schema.getNodes().add(node("group_0", "group"));

      ValidationResult validation = controller.validate(runtimeRequest(schema, singleton("name", "Ada")));
      assertThat(validation.isValid()).as(String.valueOf(validation.getErrors())).isTrue();

      Map<String, Object> run = controller.run(runtimeRequest(schema, singleton("name", "Ada")));
      assertThat(run).containsKey("taskID");

      String taskID = String.valueOf(run.get("taskID"));
      assertThat(controller.result(taskID).get("outputs")).isEqualTo(singleton("name", "Ada"));
      assertThat(controller.report(taskID, -1L, -1L).getWorkflowStatus()).containsEntry("status", "succeeded");
      assertThat(controller.components("base", null)).isEmpty();
    });
  }

  private Map<String, Object> singleton(String key, Object value) {
    Map<String, Object> map = new LinkedHashMap<String, Object>();
    map.put(key, value);
    return map;
  }

  private Map<String, Object> runtimeRequest(WorkflowSchema schema, Map<String, Object> inputs) {
    Map<String, Object> map = new LinkedHashMap<String, Object>();
    map.put("schema", schema);
    map.put("inputs", inputs);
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
