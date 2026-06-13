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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class WorkflowRuntimeBuilderExtensionTest {

  @Test
  void builderSupportsBulkRegisteringAndUnregisteringNodeExecutors() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .registerExecutors(Arrays.<NodeExecutor>asList(new EchoExecutor()))
        .unregisterExecutor("llm")
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(schema("echo_0", "echo"), singleton("name", "Ada")));
      assertThat(runtime.awaitResult(taskID, 1000L)).containsEntry("echo", "Ada");

      String llmTaskID = runtime.run(new TaskRunInput(schema("llm_0", "llm"), singleton("name", "Ada")));
      assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
        @Override
        public void call() throws Throwable {
          runtime.awaitResult(llmTaskID, 1000L);
        }
      }).hasMessageContaining("No executor found for node type: llm");
    } finally {
      runtime.shutdown();
    }
  }

  private WorkflowSchema schema(String middleId, String middleType) {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowNodeSchema middle = node(middleId, middleType);
    WorkflowNodeSchema end = node("end_0", "end");
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, middle, end));
    schema.setEdges(Arrays.asList(edge("start_0", middleId), edge(middleId, "end_0")));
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

  private static class EchoExecutor implements NodeExecutor {
    @Override
    public String type() {
      return "echo";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) {
      return new ExecutionResult(new LinkedHashMap<String, Object>(singletonOutput(context)));
    }

    private Map<String, Object> singletonOutput(ExecutionContext context) {
      Map<String, Object> output = new LinkedHashMap<String, Object>();
      output.put("echo", context.getInputs().get("name"));
      return output;
    }
  }
}
