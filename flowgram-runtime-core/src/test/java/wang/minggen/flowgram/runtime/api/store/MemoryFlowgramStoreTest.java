package wang.minggen.flowgram.runtime.api.store;

import wang.minggen.flowgram.runtime.api.TaskRunInput;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.observability.CanvasNodeState;
import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import wang.minggen.flowgram.runtime.observability.NodeRunState;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MemoryFlowgramStoreTest {

  @Test
  void storesTaskLifecycleTraceCancellationAndLeaseState() {
    MemoryFlowgramStore store = new MemoryFlowgramStore();
    Map<String, Object> inputs = new LinkedHashMap<String, Object>();
    inputs.put("name", "Ada");

    store.createTask(FlowgramTaskRecord.running("task-1", inputs));
    assertThat(store.task("task-1").getStatus()).isEqualTo(FlowgramTaskStatus.RUNNING);

    Map<String, Object> outputs = new LinkedHashMap<String, Object>();
    outputs.put("greeting", "Hello Ada");
    store.updateTaskStatus("task-1", FlowgramTaskStatus.SUCCEEDED, outputs, null);
    assertThat(store.task("task-1").getOutputs()).containsEntry("greeting", "Hello Ada");
    assertThat(store.task("task-1").getCompletedAt()).isGreaterThan(0L);

    store.appendLog("task-1", new ExecutionLog(1L, 100L, "task-1", "node-1", "echo",
        "start", "started", null));
    store.appendLog("task-1", new ExecutionLog(2L, 101L, "task-1", "node-1", "echo",
        "success", "done", null));
    assertThat(store.logs("task-1", 1L)).extracting("sequence").containsExactly(2L);

    store.appendEvent("task-1", new ExecutionEvent(1L, 100L, "task-1", "node-1", "echo", "start"));
    store.appendEvent("task-1", new ExecutionEvent(2L, 101L, "task-1", "node-1", "echo", "success"));
    assertThat(store.events("task-1", 0L)).hasSize(2);

    Map<String, CanvasNodeState> nodes = new LinkedHashMap<String, CanvasNodeState>();
    nodes.put("node-1", new CanvasNodeState("node-1", "echo", NodeRunState.SUCCESS,
        100L, 101L, 1L, null));
    store.updateCanvasState(new CanvasState("task-1", 2L, nodes));
    assertThat(store.canvasState("task-1", 1L).getVersion()).isEqualTo(2L);
    assertThat(store.canvasState("task-1", 2L)).isNull();

    store.requestCancellation("task-1");
    assertThat(store.cancellationRequested("task-1")).isTrue();

    assertThat(store.acquireLease("task-1", "worker-a", 1000L)).isTrue();
    assertThat(store.acquireLease("task-1", "worker-b", 1000L)).isFalse();
    assertThat(store.releaseLease("task-1", "worker-b")).isFalse();
    assertThat(store.releaseLease("task-1", "worker-a")).isTrue();
    assertThat(store.acquireLease("task-1", "worker-b", 1000L)).isTrue();
  }

  @Test
  void workflowRuntimeCreatesAndCompletesTasksInConfiguredStore() throws Exception {
    MemoryFlowgramStore store = new MemoryFlowgramStore();
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .store(store)
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(schema(), Collections.<String, Object>emptyMap()));

      runtime.awaitResult(taskID, 1000L);

      FlowgramTaskRecord task = store.task(taskID);
      assertThat(task).isNotNull();
      assertThat(task.getStatus()).isEqualTo(FlowgramTaskStatus.SUCCEEDED);
      assertThat(task.getOutputs()).isEmpty();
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
