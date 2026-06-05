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

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkflowRuntimeConfigurationTest {

  @Test
  void runtimeStopsWhenMaxExecutionStepsExceeded() {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .maxExecutionSteps(3)
        .registerExecutor(new PassExecutor())
        .build();
    try {
      assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
        @Override
        public void call() throws Throwable {
          String taskID = runtime.run(new TaskRunInput(loopSchema(), new LinkedHashMap<String, Object>()));
          runtime.awaitResult(taskID, 1000L);
        }
      }).hasMessageContaining("MAX_EXECUTION_STEPS_EXCEEDED");
    } finally {
      runtime.shutdown();
    }
  }

  private WorkflowSchema loopSchema() {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowNodeSchema pass = node("pass_0", "pass");
    WorkflowNodeSchema end = node("end_0", "end");
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, pass, end));
    schema.setEdges(Arrays.asList(edge("start_0", "pass_0"), edge("pass_0", "pass_0")));
    return schema;
  }

  private WorkflowNodeSchema node(String id, String type) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    return node;
  }

  private WorkflowEdgeSchema edge(String source, String target) {
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID(source);
    edge.setTargetNodeID(target);
    return edge;
  }

  private static class PassExecutor implements NodeExecutor {
    @Override
    public String type() {
      return "pass";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) {
      return new ExecutionResult(context.getInputs());
    }
  }
}
