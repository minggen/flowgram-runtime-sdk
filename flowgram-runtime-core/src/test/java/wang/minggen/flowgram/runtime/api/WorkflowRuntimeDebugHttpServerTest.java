package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import wang.minggen.flowgram.runtime.server.DebugServerInfo;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

class WorkflowRuntimeDebugHttpServerTest {
  private final ObjectMapper mapper = new ObjectMapper();

  @Test
  void builderCanStartLocalDebugHttpServerForRuntimeApi() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .debugServerEnabled(true)
        .debugServerPort(0)
        .build();
    try {
      DebugServerInfo info = runtime.serverInfo();
      assertThat(info.isEnabled()).isTrue();
      assertThat(info.getPort()).isGreaterThan(0);

      Map<String, Object> body = new LinkedHashMap<String, Object>();
      body.put("schema", schema());
      body.put("inputs", singleton("name", "Ada"));
      Map<String, Object> runResponse = data(post(info.getPort(), "/api/runtime/run", body));
      String taskID = String.valueOf(runResponse.get("taskID"));
      assertThat(taskID).isNotBlank();

      Map<String, Object> result = data(get(info.getPort(), "/api/runtime/result?taskID=" + taskID));
      assertThat((Map<String, Object>) result.get("outputs")).containsEntry("name", "Ada");

      Map<String, Object> state = data(get(info.getPort(), "/api/runtime/canvas-state?taskID=" + taskID + "&sinceVersion=0"));
      assertThat(state.get("taskID")).isEqualTo(taskID);
      assertThat((Map<String, Object>) state.get("nodes")).containsKeys("start_0", "end_0");
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void debugHttpServerExposesValidateReportAndCancelApi() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .debugServerEnabled(true)
        .debugServerPort(0)
        .executorService(Executors.newSingleThreadExecutor())
        .registerExecutor(new BlockingExecutor())
        .build();
    try {
      DebugServerInfo info = runtime.serverInfo();

      Map<String, Object> validateResponse = data(post(info.getPort(), "/api/runtime/validate", singleton("schema", invalidSchema())));
      assertThat(validateResponse.get("valid")).isEqualTo(false);
      assertThat((java.util.List<String>) validateResponse.get("errors")).contains("Workflow schema must have an end node");

      Map<String, Object> body = new LinkedHashMap<String, Object>();
      body.put("schema", blockingSchema());
      Map<String, Object> runResponse = data(post(info.getPort(), "/api/runtime/run", body));
      String taskID = String.valueOf(runResponse.get("taskID"));
      Thread.sleep(50L);

      Map<String, Object> report = data(get(info.getPort(), "/api/runtime/report?taskID=" + taskID + "&sinceVersion=0&sinceSequence=0"));
      assertThat(report.get("taskID")).isEqualTo(taskID);
      assertThat((Map<String, Object>) report.get("canvasState")).containsEntry("taskID", taskID);
      assertThat((java.util.List<Object>) report.get("logs")).isNotEmpty();
      assertThat((java.util.List<Object>) report.get("events")).isNotEmpty();

      Map<String, Object> cancel = data(post(info.getPort(), "/api/runtime/cancel", singleton("taskID", taskID)));
      assertThat(cancel.get("cancelled")).isEqualTo(true);
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void debugHttpServerRunsSingleNodeAndReturnsFlowGramReportShape() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .debugServerEnabled(true)
        .debugServerPort(0)
        .registerExecutor(new EchoExecutor())
        .build();
    try {
      DebugServerInfo info = runtime.serverInfo();

      Map<String, Object> body = new LinkedHashMap<String, Object>();
      body.put("schema", schema("echo_0", "echo"));
      body.put("nodeID", "echo_0");
      body.put("inputs", singleton("name", "Ada"));
      Map<String, Object> runResponse = data(post(info.getPort(), "/api/runtime/node/run", body));
      String taskID = String.valueOf(runResponse.get("taskID"));
      assertThat(taskID).isNotBlank();

      Map<String, Object> report = data(get(info.getPort(), "/api/runtime/report?taskID=" + taskID + "&sinceVersion=0&sinceSequence=0"));
      assertThat(report).containsKeys("workflowStatus", "reports", "messages");
      assertThat((Map<String, Object>) report.get("reports")).containsKey("echo_0");
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void debugHttpServerSupportsConfiguredHostContextPathAndAwaitTimeout() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .debugServerEnabled(true)
        .debugServerHost("127.0.0.1")
        .debugServerPort(0)
        .debugServerContextPath("/debug")
        .debugServerAwaitTimeoutMs(100L)
        .build();
    try {
      DebugServerInfo info = runtime.serverInfo();
      assertThat(info.getHost()).isEqualTo("127.0.0.1");
      Map<String, Object> response = post(info.getPort(), "/debug/run",
          new LinkedHashMap<String, Object>() {{
            put("schema", schema());
            put("inputs", singleton("name", "Ada"));
          }});
      assertThat(response).containsEntry("success", true);
      assertThat((Map<String, Object>) response.get("data")).containsKey("taskID");
    } finally {
      runtime.shutdown();
    }
  }

  private Map<String, Object> post(int port, String path, Object body) throws Exception {
    HttpURLConnection connection = (HttpURLConnection) new URL("http://127.0.0.1:" + port + path).openConnection();
    connection.setRequestMethod("POST");
    connection.setRequestProperty("Content-Type", "application/json");
    connection.setDoOutput(true);
    OutputStream output = connection.getOutputStream();
    output.write(mapper.writeValueAsBytes(body));
    output.close();
    return read(connection);
  }

  private Map<String, Object> get(int port, String path) throws Exception {
    HttpURLConnection connection = (HttpURLConnection) new URL("http://127.0.0.1:" + port + path).openConnection();
    connection.setRequestMethod("GET");
    return read(connection);
  }

  private Map<String, Object> read(HttpURLConnection connection) throws Exception {
    assertThat(connection.getResponseCode()).isBetween(200, 299);
    InputStream input = connection.getInputStream();
    try {
      return mapper.readValue(input, new TypeReference<Map<String, Object>>() {
      });
    } finally {
      input.close();
    }
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> data(Map<String, Object> response) {
    assertThat(response).containsEntry("success", true);
    return (Map<String, Object>) response.get("data");
  }

  private Map<String, Object> singleton(String key, Object value) {
    Map<String, Object> map = new LinkedHashMap<String, Object>();
    map.put(key, value);
    return map;
  }

  private WorkflowSchema schema() {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowNodeSchema end = node("end_0", "end");
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, end));
    schema.setEdges(Arrays.asList(edge("start_0", "end_0")));
    return schema;
  }

  private WorkflowSchema invalidSchema() {
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(node("start_0", "start")));
    return schema;
  }

  private WorkflowSchema blockingSchema() {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowNodeSchema block = node("block_0", "block");
    WorkflowNodeSchema end = node("end_0", "end");
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, block, end));
    schema.setEdges(Arrays.asList(edge("start_0", "block_0"), edge("block_0", "end_0")));
    return schema;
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
