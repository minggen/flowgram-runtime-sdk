package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.api.store.FlowgramTaskStatus;
import wang.minggen.flowgram.runtime.api.store.MemoryFlowgramStore;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.observability.CanvasState;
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

class WorkflowRuntimeStoreBackedTest {

  @Test
  void mirrorsRuntimeTraceIntoConfiguredStore() throws Exception {
    MemoryFlowgramStore store = new MemoryFlowgramStore();
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .store(store)
        .registerExecutor(new EchoExecutor())
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(schema("echo_0", "echo"), singleton("name", "Ada")));

      runtime.awaitResult(taskID, 1000L);

      assertThat(store.logs(taskID, 0L)).extracting("nodeID").contains("start_0", "echo_0", "end_0");
      assertThat(store.events(taskID, 0L)).extracting("eventType").contains("NODE_START", "NODE_SUCCESS");
      assertThat(store.canvasState(taskID, 0L).getNodes()).containsKeys("start_0", "echo_0", "end_0");
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void sharedStoreAllowsAnotherRuntimeToQueryCompletedTask() throws Exception {
    MemoryFlowgramStore store = new MemoryFlowgramStore();
    WorkflowRuntime writer = WorkflowRuntime.builder()
        .store(store)
        .registerExecutor(new EchoExecutor())
        .build();
    WorkflowRuntime reader = WorkflowRuntime.builder()
        .store(store)
        .registerExecutor(new EchoExecutor())
        .build();
    try {
      String taskID = writer.run(new TaskRunInput(schema("echo_0", "echo"), singleton("name", "Ada")));
      writer.awaitResult(taskID, 1000L);

      assertThat(reader.logs(taskID, 0L)).extracting("nodeID").contains("echo_0");
      assertThat(reader.events(taskID, 0L)).extracting("nodeID").contains("echo_0");
      CanvasState canvasState = reader.canvasState(taskID, 0L);
      assertThat(canvasState).isNotNull();
      assertThat(canvasState.getNodes()).containsKey("echo_0");
      assertThat(reader.report(taskID, 0L, 0L).getWorkflowStatus()).containsEntry("status", "succeeded");
    } finally {
      writer.shutdown();
      reader.shutdown();
    }
  }

  @Test
  void sharedStoreCancellationIsObservedByRunningRuntime() throws Exception {
    MemoryFlowgramStore store = new MemoryFlowgramStore();
    CooperativeBlockingExecutor executor = new CooperativeBlockingExecutor();
    WorkflowRuntime runner = WorkflowRuntime.builder()
        .store(store)
        .registerExecutor(executor)
        .build();
    WorkflowRuntime controller = WorkflowRuntime.builder()
        .store(store)
        .registerExecutor(new EchoExecutor())
        .build();
    try {
      String taskID = runner.run(new TaskRunInput(schema("block_0", "block"), null));
      assertThat(executor.started.await(1000L, TimeUnit.MILLISECONDS)).isTrue();

      assertThat(controller.cancel(taskID)).isTrue();

      assertThat(executor.cancelObserved.await(1000L, TimeUnit.MILLISECONDS)).isTrue();
      assertThat(store.cancellationRequested(taskID)).isTrue();
      assertThat(store.task(taskID).getStatus()).isEqualTo(FlowgramTaskStatus.CANCELED);
    } finally {
      runner.shutdown();
      controller.shutdown();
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

  private Map<String, Object> singleton(String key, Object value) {
    Map<String, Object> map = new LinkedHashMap<String, Object>();
    map.put(key, value);
    return map;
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

  private static class EchoExecutor implements NodeExecutor {
    @Override
    public String type() {
      return "echo";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) {
      return new ExecutionResult(new LinkedHashMap<String, Object>(context.getInputs()));
    }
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
}
