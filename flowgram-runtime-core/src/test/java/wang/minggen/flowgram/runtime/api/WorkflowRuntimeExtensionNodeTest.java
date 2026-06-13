package wang.minggen.flowgram.runtime.api;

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
class WorkflowRuntimeExtensionNodeTest {

  @Test
  void builderRegistersCustomNodeExecutorUsedDuringRun() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .registerDefaultExecutors(true)
        .registerExecutor(new AddGreetingExecutor())
        .build();

    Map<String, Object> inputs = new LinkedHashMap<String, Object>();
    inputs.put("name", "Ada");
    String taskID = runtime.run(new TaskRunInput(schema(), inputs));

    Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

    assertThat(outputs).containsEntry("greeting", "Hello Ada");
  }

  private WorkflowSchema schema() {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowNodeSchema custom = node("custom_0", "add-greeting");
    WorkflowNodeSchema end = node("end_0", "end");
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, custom, end));
    schema.setEdges(Arrays.asList(edge("start_0", "custom_0"), edge("custom_0", "end_0")));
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

  private static class AddGreetingExecutor implements NodeExecutor {
    @Override
    public String type() {
      return "add-greeting";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) {
      Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
      outputs.put("greeting", "Hello " + context.getInputs().get("name"));
      return new ExecutionResult(outputs);
    }
  }
}
