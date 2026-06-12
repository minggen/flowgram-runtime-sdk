package wang.minggen.flowgram.runtime.api.store;

import org.junit.jupiter.api.Test;
import wang.minggen.flowgram.runtime.api.TaskRunInput;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.api.store.redis.InMemoryRedisStoreClient;
import wang.minggen.flowgram.runtime.api.store.redis.RedisFlowgramStore;
import wang.minggen.flowgram.runtime.observability.CanvasNodeState;
import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import wang.minggen.flowgram.runtime.observability.NodeRunState;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RedisFlowgramStoreTest {

  @Test
  void twoStoresSharingClientSeeTheSameTaskTraceCancellationAndLeaseState() {
    InMemoryRedisStoreClient client = new InMemoryRedisStoreClient();
    RedisFlowgramStore writer = new RedisFlowgramStore(client, "test");
    RedisFlowgramStore reader = new RedisFlowgramStore(client, "test");

    Map<String, Object> inputs = new LinkedHashMap<String, Object>();
    inputs.put("name", "Ada");
    writer.createTask(FlowgramTaskRecord.running("task-1", inputs));
    writer.updateTaskStatus("task-1", FlowgramTaskStatus.SUCCEEDED,
        Collections.<String, Object>singletonMap("greeting", "Hello Ada"), null);

    writer.appendLog("task-1", new ExecutionLog(1L, 100L, "task-1", "node-1", "echo",
        "start", "started", null));
    writer.appendEvent("task-1", new ExecutionEvent(1L, 100L, "task-1", "node-1", "echo", "start"));
    Map<String, CanvasNodeState> nodes = new LinkedHashMap<String, CanvasNodeState>();
    nodes.put("node-1", new CanvasNodeState("node-1", "echo", NodeRunState.SUCCESS,
        100L, 101L, 1L, null));
    writer.updateCanvasState(new CanvasState("task-1", 1L, nodes));
    writer.requestCancellation("task-1");

    assertThat(reader.task("task-1").getStatus()).isEqualTo(FlowgramTaskStatus.SUCCEEDED);
    assertThat(reader.task("task-1").getOutputs()).containsEntry("greeting", "Hello Ada");
    assertThat(reader.logs("task-1", 0L)).hasSize(1);
    assertThat(reader.events("task-1", 0L)).hasSize(1);
    assertThat(reader.canvasState("task-1", 0L).getNodes()).containsKey("node-1");
    assertThat(reader.cancellationRequested("task-1")).isTrue();

    assertThat(writer.acquireLease("lease-1", "worker-a", 1000L)).isTrue();
    assertThat(reader.acquireLease("lease-1", "worker-b", 1000L)).isFalse();
    assertThat(reader.releaseLease("lease-1", "worker-b")).isFalse();
    assertThat(reader.releaseLease("lease-1", "worker-a")).isTrue();
    assertThat(reader.acquireLease("lease-1", "worker-b", 1000L)).isTrue();
  }

  @Test
  void workflowRuntimeCanUseRedisCompatibleStore() throws Exception {
    InMemoryRedisStoreClient client = new InMemoryRedisStoreClient();
    RedisFlowgramStore store = new RedisFlowgramStore(client, "runtime");
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .store(store)
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(schema(), Collections.<String, Object>emptyMap()));

      runtime.awaitResult(taskID, 1000L);

      assertThat(store.task(taskID).getStatus()).isEqualTo(FlowgramTaskStatus.SUCCEEDED);
      assertThat(store.logs(taskID, -1L)).isNotEmpty();
      assertThat(store.events(taskID, -1L)).isNotEmpty();
    } finally {
      runtime.shutdown();
    }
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
    node.setData(new LinkedHashMap<String, Object>());
    return node;
  }
}
