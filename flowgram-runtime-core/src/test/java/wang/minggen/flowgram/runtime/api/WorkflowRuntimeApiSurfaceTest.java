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

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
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
      assertThat(report.getWorkflowStatus()).containsKey("status");
      assertThat(report.getReports()).containsKey("block_0");

      assertThat(runtime.cancel(taskID)).isTrue();
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void runNodeExecutesOnlyTargetNodeAndProducesNodeReport() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .registerExecutor(new EchoExecutor())
        .build();
    try {
      Map<String, Object> inputs = new LinkedHashMap<String, Object>();
      inputs.put("name", "Ada");
      String taskID = runtime.runNode(new NodeRunInput(schema("echo_0", "echo"), "echo_0", inputs));

      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);
      TaskReport report = runtime.report(taskID, 0L, 0L);

      assertThat(outputs).containsEntry("echo", "Ada");
      assertThat(report.getReports()).containsKey("echo_0");
      assertThat(report.getReports()).containsKey("start_0");
      assertThat(String.valueOf(report.getReports().get("start_0"))).contains("pending");
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  @SuppressWarnings("unchecked")
  void reportKeepsCompletedWorkflowTerminated() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .registerExecutor(new EchoExecutor())
        .build();
    try {
      Map<String, Object> inputs = new LinkedHashMap<String, Object>();
      inputs.put("name", "Ada");
      String taskID = runtime.run(new TaskRunInput(schema("echo_0", "echo"), inputs));

      runtime.awaitResult(taskID, 1000L);
      TaskReport firstReport = runtime.report(taskID, 0L, 0L);
      Thread.sleep(10L);
      TaskReport secondReport = runtime.report(taskID, 0L, 0L);

      Map<String, Object> firstStatus = firstReport.getWorkflowStatus();
      Map<String, Object> secondStatus = secondReport.getWorkflowStatus();
      assertThat(firstStatus).containsEntry("status", "succeeded");
      assertThat(firstStatus).containsEntry("terminated", true);
      assertThat(secondStatus).containsEntry("status", "succeeded");
      assertThat(secondStatus).containsEntry("terminated", true);
      assertThat(secondStatus.get("endTime")).isEqualTo(firstStatus.get("endTime"));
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

  private static class EchoExecutor implements NodeExecutor {
    @Override
    public String type() {
      return "echo";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) {
      Map<String, Object> outputs = new LinkedHashMap<String, Object>();
      outputs.put("echo", context.getInputs().get("name"));
      return new ExecutionResult(outputs);
    }
  }
}
