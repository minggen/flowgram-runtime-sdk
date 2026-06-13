package wang.minggen.flowgram.runtime.api;

import org.junit.jupiter.api.Test;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class WorkflowTaskRetentionTest {

  @Test
  void expiresCompletedTasksByStoreTtl() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .taskRetentionOptions(TaskRetentionOptions.builder()
            .succeededTtl(Duration.ofMillis(20))
            .failedTtl(Duration.ofMillis(20))
            .cancelledTtl(Duration.ofMillis(20))
            .maxTasks(100)
            .build())
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(schema(), Collections.<String, Object>emptyMap()));
      assertThat(runtime.awaitResult(taskID, 1000L)).isNotNull();
      assertThat(runtime.report(taskID, 0L, 0L).getWorkflowStatus().get("terminated")).isEqualTo(true);

      Thread.sleep(60L);

      assertThat(runtime.result(taskID)).isNull();
      assertThat(runtime.report(taskID, 0L, 0L).getWorkflowStatus().get("status")).isEqualTo("failed");
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void keepsRunningTasksEvenWhenCompletedTtlIsShort() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .registerExecutor(new BlockingExecutor())
        .taskRetentionOptions(TaskRetentionOptions.builder()
            .succeededTtl(Duration.ofMillis(1))
            .failedTtl(Duration.ofMillis(1))
            .cancelledTtl(Duration.ofMillis(1))
            .maxTasks(100)
            .build())
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(blockingSchema(), Collections.<String, Object>emptyMap()));
      Thread.sleep(30L);

      assertThat(runtime.report(taskID, 0L, 0L).getWorkflowStatus().get("status")).isEqualTo("processing");
      runtime.cancel(taskID);
    } finally {
      runtime.shutdown();
    }
  }

  private WorkflowSchema schema() {
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(node("start_0", "start"), node("end_0", "end")));
    schema.setEdges(Collections.singletonList(edge("start_0", "end_0")));
    return schema;
  }

  private WorkflowSchema blockingSchema() {
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(node("start_0", "start"), node("block_0", "block"), node("end_0", "end")));
    schema.setEdges(Arrays.asList(edge("start_0", "block_0"), edge("block_0", "end_0")));
    return schema;
  }

  private WorkflowNodeSchema node(String id, String type) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    return node;
  }

  private WorkflowEdgeSchema edge(String from, String to) {
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID(from);
    edge.setTargetNodeID(to);
    return edge;
  }

  private static class BlockingExecutor implements wang.minggen.flowgram.runtime.node.NodeExecutor {
    @Override
    public String type() {
      return "block";
    }

    @Override
    public wang.minggen.flowgram.runtime.node.ExecutionResult execute(
        wang.minggen.flowgram.runtime.node.ExecutionContext context) throws Exception {
      Thread.sleep(500L);
      return new wang.minggen.flowgram.runtime.node.ExecutionResult(context.getInputs());
    }
  }
}
