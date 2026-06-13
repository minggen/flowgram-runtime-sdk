package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.exception.FlowRuntimeException;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class WorkflowRuntimeCancellationTest {

  @Test
  void exposesCancellationTokenToRunningNodeExecutors() throws Exception {
    CooperativeBlockingExecutor executor = new CooperativeBlockingExecutor();
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .registerExecutor(executor)
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(schema("block_0", "block"), null));
      assertThat(executor.started.await(1000L, TimeUnit.MILLISECONDS)).isTrue();

      assertThat(runtime.cancel(taskID)).isTrue();

      assertThat(executor.cancelObserved.await(1000L, TimeUnit.MILLISECONDS)).isTrue();
      assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
        @Override
        public void call() throws Throwable {
          runtime.awaitResult(taskID, 1000L);
        }
      }).isInstanceOf(java.util.concurrent.CancellationException.class);
      assertThat(runtime.report(taskID, 0L, 0L).getWorkflowStatus()).containsEntry("status", "canceled");
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void failsNodeExecutionWhenDefaultNodeTimeoutIsExceeded() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .executionOptions(WorkflowExecutionOptions.builder()
            .defaultNodeTimeoutMs(50L)
            .build())
        .registerExecutor(new SlowExecutor())
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(schema("slow_0", "slow"), null));

      assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
        @Override
        public void call() throws Throwable {
          runtime.awaitResult(taskID, 1000L);
        }
      }).hasCauseInstanceOf(FlowRuntimeException.class)
          .hasMessageContaining("NODE_EXECUTION_TIMEOUT: Node execution timed out after 50ms: slow_0");
      assertThat(runtime.report(taskID, 0L, 0L).getWorkflowStatus()).containsEntry("status", "failed");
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

  private static class CooperativeBlockingExecutor implements NodeExecutor {
    private final CountDownLatch started = new CountDownLatch(1);
    private final CountDownLatch cancelObserved = new CountDownLatch(1);

    @Override
    public String type() {
      return "block";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) throws Exception {
      started.countDown();
      while (!context.getCancellationToken().isCancellationRequested()) {
        Thread.sleep(10L);
      }
      cancelObserved.countDown();
      return new ExecutionResult(new LinkedHashMap<String, Object>());
    }
  }

  private static class SlowExecutor implements NodeExecutor {
    @Override
    public String type() {
      return "slow";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) throws Exception {
      Thread.sleep(5000L);
      Map<String, Object> outputs = new LinkedHashMap<String, Object>();
      outputs.put("done", true);
      return new ExecutionResult(outputs);
    }
  }
}
