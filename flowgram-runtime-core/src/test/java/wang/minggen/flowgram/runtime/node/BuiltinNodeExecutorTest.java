package wang.minggen.flowgram.runtime.node;

import wang.minggen.flowgram.runtime.api.TaskRunInput;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.node.builtin.ApacheRuntimeHttpClient;
import wang.minggen.flowgram.runtime.node.builtin.HttpClientOptions;
import wang.minggen.flowgram.runtime.node.builtin.HttpNodeExecutor;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class BuiltinNodeExecutorTest {

  @Test
  void llmNodeReturnsMockValueInFirstVersion() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder().registerDefaultExecutors(true).build();
    String taskID = runtime.run(new TaskRunInput(schema(node("llm_0", "llm", singleton("outputKey", "answer"))), null));

    Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

    assertThat(outputs).containsEntry("answer", "mock-llm-response");
  }

  @Test
  void codeNodeRunsMagicScriptAndStoresResult() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder().registerDefaultExecutors(true).build();
    Map<String, Object> data = new LinkedHashMap<String, Object>();
    data.put("script", "return name + '-coded';");
    data.put("outputKey", "result");
    Map<String, Object> inputs = new LinkedHashMap<String, Object>();
    inputs.put("name", "Ada");

    String taskID = runtime.run(new TaskRunInput(schema(node("code_0", "code", data)), inputs));
    Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

    assertThat(outputs).containsEntry("name", "Ada");
    assertThat(outputs).containsEntry("result", "Ada-coded");
  }

  @Test
  void codeNodeRunsMagicScriptObjectScriptAndExpandsObjectResult() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder().registerDefaultExecutors(true).build();
    Map<String, Object> script = new LinkedHashMap<String, Object>();
    script.put("language", "magic-script");
    script.put("content", "return { fullName: name + '-coded', score: 100 };");
    Map<String, Object> data = new LinkedHashMap<String, Object>();
    data.put("script", script);
    Map<String, Object> inputs = new LinkedHashMap<String, Object>();
    inputs.put("name", "Ada");

    String taskID = runtime.run(new TaskRunInput(schema(node("code_0", "code", data)), inputs));
    Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

    assertThat(outputs).containsEntry("name", "Ada");
    assertThat(outputs).containsEntry("fullName", "Ada-coded");
    assertThat(outputs).containsEntry("score", 100);
  }

  @Test
  void declaredOutputsApplyDefaultsForAnyNode() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder().registerDefaultExecutors(true).build();
    Map<String, Object> script = new LinkedHashMap<String, Object>();
    script.put("language", "magic-script");
    script.put("content", "return {};");
    Map<String, Object> data = new LinkedHashMap<String, Object>();
    data.put("script", script);
    data.put("outputs", map("type", "object", "properties", map(
        "greeting", map("type", "string", "defaultValue", "hello")
    )));

    String taskID = runtime.run(new TaskRunInput(schema(node("code_0", "code", data)), null));
    Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

    assertThat(outputs).containsEntry("greeting", "hello");
  }

  @Test
  void httpNodeCallsRemoteEndpointAndReturnsStatusAndBody() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/hello", new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws java.io.IOException {
        byte[] body = "hello-runtime".getBytes("UTF-8");
        exchange.getResponseHeaders().set("Content-Type", "text/plain");
        exchange.sendResponseHeaders(201, body.length);
        OutputStream output = exchange.getResponseBody();
        output.write(body);
        output.close();
      }
    });
    server.start();
    try {
      WorkflowRuntime runtime = localHttpRuntime();
      try {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("api", map("method", "GET", "url", flow("template",
            "http://127.0.0.1:" + server.getAddress().getPort() + "/hello")));
        data.put("headersText", flow("template", "{}"));
        data.put("paramsText", flow("template", "{}"));
        data.put("body", map("bodyType", "none"));

        String taskID = runtime.run(new TaskRunInput(schema(node("http_0", "http", data)), null));
        Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

        assertThat(outputs).containsEntry("status", 201);
        assertThat(outputs).containsEntry("body", "hello-runtime");
      } finally {
        runtime.shutdown();
      }
    } finally {
      server.stop(0);
    }
  }

  @Test
  void httpNodeResolvesTemplateHeadersParamsAndJsonBody() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    final Map<String, Object> observed = new LinkedHashMap<String, Object>();
    server.createContext("/echo", new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws java.io.IOException {
        observed.put("query", exchange.getRequestURI().getRawQuery());
        observed.put("header", exchange.getRequestHeaders().getFirst("X-Token"));
        observed.put("contentType", exchange.getRequestHeaders().getFirst("Content-Type"));
        observed.put("body", readBody(exchange));
        byte[] body = "ok".getBytes("UTF-8");
        exchange.sendResponseHeaders(200, body.length);
        OutputStream output = exchange.getResponseBody();
        output.write(body);
        output.close();
      }
    });
    server.start();
    try {
      WorkflowRuntime runtime = localHttpRuntime();
      Map<String, Object> data = new LinkedHashMap<String, Object>();
      data.put("api", map("method", "POST", "url", flow("template",
          "http://127.0.0.1:" + server.getAddress().getPort() + "/echo")));
      data.put("headersText", flow("template", "{\"X-Token\":\"{{token}}\"}"));
      data.put("paramsText", flow("template", "{\"q\":\"{{name}}\"}"));
      data.put("body", map("bodyType", "JSON", "content", flow("template", "{\"name\":\"{{name}}\"}")));
      Map<String, Object> inputs = map("name", "Ada", "token", "abc");

      String taskID = runtime.run(new TaskRunInput(schema(node("http_0", "http", data)), inputs));
      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(outputs).containsEntry("statusCode", 200);
      assertThat(outputs).containsKeys("request", "response");
      assertThat((Map<String, Object>) outputs.get("request")).containsEntry("method", "POST");
      assertThat((Map<String, Object>) outputs.get("response")).containsEntry("statusCode", 200);
      assertThat(observed).containsEntry("query", "q=Ada");
      assertThat(observed).containsEntry("header", "abc");
      assertThat(observed).containsEntry("contentType", "application/json");
      assertThat(observed).containsEntry("body", "{\"name\":\"Ada\"}");
    } finally {
      server.stop(0);
    }
  }

  @Test
  void httpNodeHandlesMissingOptionalConfigAndSkipsGetBody() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    final Map<String, Object> observed = new LinkedHashMap<String, Object>();
    server.createContext("/inspect", new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws java.io.IOException {
        observed.put("contentType", exchange.getRequestHeaders().getFirst("Content-Type"));
        observed.put("body", readBody(exchange));
        byte[] body = "ok".getBytes("UTF-8");
        exchange.sendResponseHeaders(200, body.length);
        OutputStream output = exchange.getResponseBody();
        output.write(body);
        output.close();
      }
    });
    server.start();
    try {
      WorkflowRuntime runtime = localHttpRuntime();
      Map<String, Object> data = new LinkedHashMap<String, Object>();
      data.put("api", map("method", "GET", "url", flow("template",
          "http://127.0.0.1:" + server.getAddress().getPort() + "/inspect")));
      data.put("body", map("bodyType", "JSON"));

      String taskID = runtime.run(new TaskRunInput(schema(node("http_0", "http", data)), null));
      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(outputs).containsEntry("statusCode", 200);
      assertThat(observed).containsEntry("body", "");
      assertThat(observed.get("contentType")).isNull();
    } finally {
      server.stop(0);
    }
  }

  @Test
  void httpNodeRejectsInvalidUrlClearly() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder().registerDefaultExecutors(true).build();
    try {
      Map<String, Object> data = new LinkedHashMap<String, Object>();
      data.put("api", map("method", "GET", "url", flow("template", "http:://baidu.com")));
      data.put("body", map("bodyType", "JSON"));

      String taskID = runtime.run(new TaskRunInput(schema(node("http_0", "http", data)), null));

      assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
        @Override
        public void call() throws Throwable {
          runtime.awaitResult(taskID, 1000L);
        }
      }).hasMessageContaining("HTTP 节点 URL 缺少 host 或格式非法");
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void httpNodeRunsPreAndPostScriptsAndDestructuresOutputs() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    final Map<String, Object> observed = new LinkedHashMap<String, Object>();
    server.createContext("/secure", new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws java.io.IOException {
        observed.put("query", exchange.getRequestURI().getRawQuery());
        observed.put("header", exchange.getRequestHeaders().getFirst("X-Sign"));
        observed.put("body", readBody(exchange));
        byte[] body = "{\"encrypted\":\"Ada|ok\"}".getBytes("UTF-8");
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        OutputStream output = exchange.getResponseBody();
        output.write(body);
        output.close();
      }
    });
    server.start();
    try {
      WorkflowRuntime runtime = localHttpRuntime();
      Map<String, Object> data = new LinkedHashMap<String, Object>();
      data.put("api", map("method", "POST", "url", flow("template",
          "http://127.0.0.1:" + server.getAddress().getPort() + "/secure")));
      data.put("headersText", flow("template", "{\"Content-Type\":\"application/json\"}"));
      data.put("paramsText", flow("template", "{\"q\":\"{{name}}\"}"));
      data.put("body", map("bodyType", "JSON", "content", flow("template", "{\"name\":\"{{name}}\"}")));
      data.put("advanced", map(
          "preProcessScript", map("content",
              "request.headers['X-Sign'] = name + '-signed'; request.params.trace = 't1'; return request;"),
          "postProcessScript", map("content",
              "response.body = responseJson.encrypted.replace('|', ':'); return { response: response, outputs: { parsedName: response.body.split(':')[0], finalBody: response.body } };")
      ));
      data.put("outputs", map("type", "object", "properties", map(
          "parsedName", map("type", "string"),
          "finalBody", map("type", "string")
      )));

      String taskID = runtime.run(new TaskRunInput(schema(node("http_0", "http", data)), singleton("name", "Ada")));
      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(observed).containsEntry("query", "q=Ada&trace=t1");
      assertThat(observed).containsEntry("header", "Ada-signed");
      assertThat(outputs).containsEntry("body", "Ada:ok");
      assertThat(outputs).containsEntry("parsedName", "Ada");
      assertThat(outputs).containsEntry("finalBody", "Ada:ok");
      assertThat(outputs).containsKeys("preProcessResult", "postProcessResult");
    } finally {
      server.stop(0);
    }
  }

  @Test
  void httpNodeReportsServerDisconnectClearly() throws Exception {
    ServerSocket serverSocket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
    ExecutorService acceptor = Executors.newSingleThreadExecutor();
    acceptor.submit(new Runnable() {
      @Override
      public void run() {
        try {
          Socket socket = serverSocket.accept();
          socket.close();
          serverSocket.close();
        } catch (Exception ignored) {
        }
      }
    });
    WorkflowRuntime runtime = localHttpRuntime();
    try {
      Map<String, Object> data = new LinkedHashMap<String, Object>();
      data.put("api", map("method", "GET", "url", flow("template",
          "http://127.0.0.1:" + serverSocket.getLocalPort() + "/close")));
      data.put("headersText", flow("template", "{}"));
      data.put("paramsText", flow("template", "{}"));
      data.put("body", map("bodyType", "none"));

      String taskID = runtime.run(new TaskRunInput(schema(node("http_0", "http", data)), singleton("name", "Ada")));

      assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
        @Override
        public void call() throws Throwable {
          runtime.awaitResult(taskID, 1000L);
        }
      }).hasMessageContaining("HTTP 节点请求失败");

      List<ExecutionLog> logs = runtime.logs(taskID, 0L);
      ExecutionLog failed = null;
      for (ExecutionLog log : logs) {
        if ("http_0".equals(log.getNodeID()) && "NODE_FAILED".equals(log.getEventType())) {
          failed = log;
        }
      }
      assertThat(failed).isNotNull();
      assertThat(failed.getErrorMessage()).contains("HTTP 节点请求失败");
      assertThat(failed.getInputDetail()).containsEntry("name", "Ada");
      assertThat(failed.getDataDetail()).isInstanceOf(Map.class);
      assertThat(failed.getStackTrace()).contains("org.apache.http");
    } finally {
      runtime.shutdown();
      acceptor.shutdownNow();
      serverSocket.close();
    }
  }

  private String readBody(HttpExchange exchange) throws java.io.IOException {
    java.io.InputStream input = exchange.getRequestBody();
    java.util.Scanner scanner = new java.util.Scanner(input, "UTF-8").useDelimiter("\\A");
    return scanner.hasNext() ? scanner.next() : "";
  }

  private WorkflowRuntime localHttpRuntime() {
    return WorkflowRuntime.builder()
        .registerDefaultExecutors(true)
        .registerExecutor(new HttpNodeExecutor(new ApacheRuntimeHttpClient(HttpClientOptions.builder()
            .allowPrivateNetwork(true)
            .build())))
        .build();
  }

  private WorkflowSchema schema(WorkflowNodeSchema middle) {
    WorkflowNodeSchema start = node("start_0", "start", null);
    WorkflowNodeSchema end = node("end_0", "end", null);
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, middle, end));
    schema.setEdges(Arrays.asList(edge("start_0", middle.getId()), edge(middle.getId(), "end_0")));
    return schema;
  }

  private WorkflowEdgeSchema edge(String source, String target) {
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID(source);
    edge.setTargetNodeID(target);
    return edge;
  }

  private WorkflowNodeSchema node(String id, String type, Map<String, Object> data) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    node.setData(data);
    return node;
  }

  private Map<String, Object> singleton(String key, Object value) {
    Map<String, Object> map = new LinkedHashMap<String, Object>();
    map.put(key, value);
    return map;
  }

  private Map<String, Object> map(Object... pairs) {
    Map<String, Object> map = new LinkedHashMap<String, Object>();
    for (int index = 0; index < pairs.length; index += 2) {
      map.put(String.valueOf(pairs[index]), pairs[index + 1]);
    }
    return map;
  }

  private Map<String, Object> flow(String type, Object content) {
    return map("type", type, "content", content);
  }
}
