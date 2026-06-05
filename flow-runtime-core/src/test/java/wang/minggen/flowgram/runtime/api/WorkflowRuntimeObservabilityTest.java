package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import wang.minggen.flowgram.runtime.observability.NodeRunState;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WorkflowRuntimeObservabilityTest {

  @Test
  void exposesCanvasStateLogsAndEventsForPolling() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .registerExecutor(new AddGreetingExecutor())
        .build();

    Map<String, Object> inputs = new LinkedHashMap<String, Object>();
    inputs.put("name", "Ada");
    String taskID = runtime.run(new TaskRunInput(schema(), inputs));

    runtime.awaitResult(taskID, 1000L);

    CanvasState state = runtime.canvasState(taskID, 0L);
    assertThat(state.getTaskID()).isEqualTo(taskID);
    assertThat(state.getVersion()).isGreaterThan(0L);
    assertThat(state.getNodes().get("start_0").getStatus()).isEqualTo(NodeRunState.SUCCESS);
    assertThat(state.getNodes().get("custom_0").getStatus()).isEqualTo(NodeRunState.SUCCESS);
    assertThat(state.getNodes().get("end_0").getStatus()).isEqualTo(NodeRunState.SUCCESS);

    List<ExecutionLog> logs = runtime.logs(taskID, 0L);
    assertThat(logs).extracting("nodeID").contains("start_0", "custom_0", "end_0");
    assertThat(logs).extracting("eventType").contains("NODE_START", "NODE_SUCCESS");
    ExecutionLog customSuccess = null;
    for (ExecutionLog log : logs) {
      if ("custom_0".equals(log.getNodeID()) && "NODE_SUCCESS".equals(log.getEventType())) {
        customSuccess = log;
      }
    }
    assertThat(customSuccess).isNotNull();
    assertThat(customSuccess.getTraceID()).isEqualTo(taskID);
    assertThat(customSuccess.getSpanID()).isEqualTo("custom_0");
    assertThat(customSuccess.getLevel()).isEqualTo("INFO");
    assertThat(customSuccess.getDurationMs()).isGreaterThanOrEqualTo(0L);
    assertThat(customSuccess.getInputSummary()).contains("name");
    assertThat(customSuccess.getOutputSummary()).contains("greeting");

    List<ExecutionEvent> events = runtime.events(taskID, 0L);
    assertThat(events).extracting("nodeID").contains("custom_0");
    assertThat(events).extracting("eventType").contains("NODE_SUCCESS");

    assertThat(runtime.logs(taskID, logs.get(logs.size() - 1).getSequence())).isEmpty();
    assertThat(runtime.events(taskID, events.get(events.size() - 1).getSequence())).isEmpty();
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
