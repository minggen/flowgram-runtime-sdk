package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.domain.validation.ValidationResult;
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
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

class WorkflowRuntimeApiSurfaceTest {

  @Test
  void exposesValidateReportAndCancelApi() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .executorService(Executors.newSingleThreadExecutor())
        .registerExecutor(new BlockingExecutor())
        .build();
    try {
      ValidationResult validation = runtime.validate(schema("start_0", "start"));
      assertThat(validation.isValid()).isFalse();
      assertThat(validation.getErrors()).contains("Workflow schema must have an end node");

      String taskID = runtime.run(new TaskRunInput(schema("block_0", "block"), null));
      Thread.sleep(50L);

      TaskReport report = runtime.report(taskID, 0L, 0L);
      assertThat(report.getTaskID()).isEqualTo(taskID);
      assertThat(report.getCanvasState().getNodes()).containsKey("block_0");
      assertThat(report.getLogs()).isNotEmpty();
      assertThat(report.getEvents()).isNotEmpty();

      assertThat(runtime.cancel(taskID)).isTrue();
    } finally {
      runtime.shutdown();
    }
  }

  private WorkflowSchema schema(String middleId, String middleType) {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowNodeSchema middle = node(middleId, middleType);
    WorkflowNodeSchema end = node("end_0", "end");
    WorkflowSchema schema = new WorkflowSchema();
    if ("start".equals(middleType)) {
      schema.setNodes(Arrays.asList(start));
      return schema;
    }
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

  private static class BlockingExecutor implements NodeExecutor {
    @Override
    public String type() {
      return "block";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) throws Exception {
      Thread.sleep(5000L);
      return new ExecutionResult(new LinkedHashMap<String, Object>());
    }
  }
}
