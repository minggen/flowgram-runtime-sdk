package wang.minggen.flowgram.runtime.api;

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
class WorkflowRuntimeBasicTest {

  @Test
  void runsBasicStartToEndWorkflowAndReturnsInputsAsOutputs() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .registerDefaultExecutors(true)
        .build();

    Map<String, Object> inputs = new LinkedHashMap<String, Object>();
    inputs.put("name", "Ada");
    String taskID = runtime.run(new TaskRunInput(schema(), inputs));

    Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

    assertThat(outputs).containsEntry("name", "Ada");
    assertThat(runtime.result(taskID)).containsEntry("name", "Ada");
  }

  private WorkflowSchema schema() {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowNodeSchema end = node("end_0", "end");
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID("start_0");
    edge.setTargetNodeID("end_0");
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, end));
    schema.setEdges(Arrays.asList(edge));
    return schema;
  }

  private WorkflowNodeSchema node(String id, String type) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    return node;
  }
}
