package wang.minggen.flowgram.runtime.server;

import wang.minggen.flowgram.runtime.api.NodeRunInput;
import wang.minggen.flowgram.runtime.api.TaskRunInput;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.core.RuntimeApiFields;
import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.core.RuntimeDefaults;
import wang.minggen.flowgram.runtime.domain.validation.ValidationResult;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import wang.minggen.flowgram.runtime.util.RuntimeExecutors;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 调试 HTTP 服务的核心类型。
 */
public class RuntimeDebugHttpServer {
  private final WorkflowRuntime runtime;
  private final HttpServer server;
  private final DebugServerConfig config;
  private final ExecutorService executorService;
  private final ApiResponseWriter writer;
  private final HttpExchangeUtils http;
  private final FlowEditorStaticResourceHandler flowEditorResources;
  private final Map<String, RegisteredDebugEndpoint> extensionEndpoints =
      new ConcurrentHashMap<String, RegisteredDebugEndpoint>();

  public RuntimeDebugHttpServer(WorkflowRuntime runtime, DebugServerConfig config) throws IOException {
    this.runtime = runtime;
    this.config = config;
    this.server = HttpServer.create(new InetSocketAddress(config.getHost(), config.getPort()), 0);
    this.executorService = RuntimeExecutors.bounded("flowgram-runtime-debug-http",
        RuntimeDefaults.DEBUG_HTTP_CORE_THREADS,
        RuntimeDefaults.DEBUG_HTTP_MAX_THREADS,
        RuntimeDefaults.DEBUG_HTTP_QUEUE_CAPACITY);
    this.writer = new ApiResponseWriter();
    this.http = new HttpExchangeUtils(writer);
    this.flowEditorResources = new FlowEditorStaticResourceHandler(config, writer);
    this.server.setExecutor(executorService);
    bind();
  }

  public void start() {
    server.start();
  }

  public void stop() {
    server.stop(0);
    executorService.shutdownNow();
  }

  public DebugServerInfo info() {
    return new DebugServerInfo(true, config.getHost(), server.getAddress().getPort());
  }

  public void registerEndpoint(String endpoint, String method, DebugHttpHandler handler) {
    final String fullPath = path(normalizeEndpoint(endpoint));
    RegisteredDebugEndpoint previous = extensionEndpoints.put(fullPath,
        new RegisteredDebugEndpoint(method, handler));
    if (previous != null) {
      return;
    }
    server.createContext(fullPath, new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        handleExtensionEndpoint(fullPath, exchange);
      }
    });
  }

  private void bind() {
    register(RuntimeConstants.API_ENDPOINT_RUN, new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        handleRun(exchange);
      }
    });
    register(RuntimeConstants.API_ENDPOINT_NODE_RUN, new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        handleNodeRun(exchange);
      }
    });
    register(RuntimeConstants.API_ENDPOINT_RESULT, new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        handleResult(exchange);
      }
    });
    register(RuntimeConstants.API_ENDPOINT_CANVAS_STATE, new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        handleCanvasState(exchange);
      }
    });
    register(RuntimeConstants.API_ENDPOINT_LOGS, new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        handleLogs(exchange);
      }
    });
    register(RuntimeConstants.API_ENDPOINT_EVENTS, new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        handleEvents(exchange);
      }
    });
    register(RuntimeConstants.API_ENDPOINT_VALIDATE, new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        handleValidate(exchange);
      }
    });
    register(RuntimeConstants.API_ENDPOINT_REPORT, new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        handleReport(exchange);
      }
    });
    register(RuntimeConstants.API_ENDPOINT_CANCEL, new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        handleCancel(exchange);
      }
    });
    if (config.isFlowEditorEnabled()) {
      server.createContext(config.getFlowEditorPath(), new HttpHandler() {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
          handleFlowEditor(exchange);
        }
      });
    }
  }

  private void register(String endpoint, HttpHandler handler) {
    server.createContext(path(endpoint), handler);
  }

  private void handleRun(HttpExchange exchange) throws IOException {
    if (!http.require(exchange, RuntimeConstants.HTTP_POST)) {
      return;
    }
    Map<String, Object> request = http.readMap(exchange.getRequestBody());
    WorkflowSchema schema = http.readSchema(request.get(RuntimeApiFields.SCHEMA));
    String taskID = runtime.run(new TaskRunInput(schema, http.mapValue(request.get(RuntimeApiFields.INPUTS))));
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put(RuntimeApiFields.TASK_ID, taskID);
    writer.write(exchange, response);
  }

  private void handleNodeRun(HttpExchange exchange) throws IOException {
    if (!http.require(exchange, RuntimeConstants.HTTP_POST)) {
      return;
    }
    Map<String, Object> request = http.readMap(exchange.getRequestBody());
    WorkflowSchema schema = http.readSchema(request.get(RuntimeApiFields.SCHEMA));
    String taskID = runtime.runNode(new NodeRunInput(schema, String.valueOf(request.get(RuntimeApiFields.NODE_ID)),
        http.mapValue(request.get(RuntimeApiFields.INPUTS))));
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put(RuntimeApiFields.TASK_ID, taskID);
    writer.write(exchange, response);
  }

  private void handleResult(HttpExchange exchange) throws IOException {
    if (!http.require(exchange, RuntimeConstants.HTTP_GET)) {
      return;
    }
    String taskID = http.query(exchange).get(RuntimeApiFields.TASK_ID);
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    try {
      response.put(RuntimeApiFields.TASK_ID, taskID);
      response.put(RuntimeApiFields.OUTPUTS, runtime.awaitResult(taskID, config.getAwaitTimeoutMs()));
      writer.write(exchange, response);
    } catch (Exception exception) {
      writer.writeError(exchange, RuntimeConstants.HTTP_INTERNAL_ERROR, exception.getMessage());
    }
  }

  private void handleCanvasState(HttpExchange exchange) throws IOException {
    if (!http.require(exchange, RuntimeConstants.HTTP_GET)) {
      return;
    }
    Map<String, String> query = http.query(exchange);
    writer.write(exchange, runtime.canvasState(query.get(RuntimeApiFields.TASK_ID),
        http.parseLong(query.get(RuntimeApiFields.SINCE_VERSION))));
  }

  private void handleLogs(HttpExchange exchange) throws IOException {
    if (!http.require(exchange, RuntimeConstants.HTTP_GET)) {
      return;
    }
    Map<String, String> query = http.query(exchange);
    writer.write(exchange, runtime.logs(query.get(RuntimeApiFields.TASK_ID),
        http.parseLong(query.get(RuntimeApiFields.SINCE_SEQUENCE))));
  }

  private void handleEvents(HttpExchange exchange) throws IOException {
    if (!http.require(exchange, RuntimeConstants.HTTP_GET)) {
      return;
    }
    Map<String, String> query = http.query(exchange);
    writer.write(exchange, runtime.events(query.get(RuntimeApiFields.TASK_ID),
        http.parseLong(query.get(RuntimeApiFields.SINCE_SEQUENCE))));
  }

  private void handleValidate(HttpExchange exchange) throws IOException {
    if (!http.require(exchange, RuntimeConstants.HTTP_POST)) {
      return;
    }
    Map<String, Object> request = http.readMap(exchange.getRequestBody());
    WorkflowSchema schema = http.readSchema(request.get(RuntimeApiFields.SCHEMA));
    ValidationResult validation = runtime.validate(schema);
    writer.write(exchange, validation);
  }

  private void handleReport(HttpExchange exchange) throws IOException {
    if (!http.require(exchange, RuntimeConstants.HTTP_GET)) {
      return;
    }
    try {
      Map<String, String> query = http.query(exchange);
      writer.write(exchange, runtime.report(query.get(RuntimeApiFields.TASK_ID),
          http.parseLong(query.get(RuntimeApiFields.SINCE_VERSION)),
          http.parseLong(query.get(RuntimeApiFields.SINCE_SEQUENCE))));
    } catch (Exception exception) {
      writer.writeError(exchange, RuntimeConstants.HTTP_INTERNAL_ERROR, exception.getMessage());
    }
  }

  private void handleCancel(HttpExchange exchange) throws IOException {
    if (!http.require(exchange, RuntimeConstants.HTTP_POST)) {
      return;
    }
    Map<String, Object> request = http.readMap(exchange.getRequestBody());
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put(RuntimeApiFields.TASK_ID, request.get(RuntimeApiFields.TASK_ID));
    response.put(RuntimeApiFields.CANCELLED, runtime.cancel(String.valueOf(request.get(RuntimeApiFields.TASK_ID))));
    writer.write(exchange, response);
  }

  private void handleFlowEditor(HttpExchange exchange) throws IOException {
    if (!http.require(exchange, RuntimeConstants.HTTP_GET)) {
      return;
    }
    flowEditorResources.write(exchange);
  }

  private void handleExtensionEndpoint(String fullPath, HttpExchange exchange) throws IOException {
    RegisteredDebugEndpoint endpoint = extensionEndpoints.get(fullPath);
    if (endpoint == null) {
      writer.writeError(exchange, RuntimeConstants.HTTP_NOT_FOUND, "Endpoint not found");
      return;
    }
    if (!http.require(exchange, endpoint.method)) {
      return;
    }
    try {
      Map<String, Object> body = RuntimeConstants.HTTP_POST.equalsIgnoreCase(endpoint.method)
          ? http.readMap(exchange.getRequestBody())
          : Collections.<String, Object>emptyMap();
      writer.write(exchange, endpoint.handler.handle(new DebugHttpRequest(http.query(exchange), body)));
    } catch (Exception exception) {
      writer.writeError(exchange, RuntimeConstants.HTTP_INTERNAL_ERROR, exception.getMessage());
    }
  }

  private String path(String endpoint) {
    return config.getContextPath() + endpoint;
  }

  private String normalizeEndpoint(String endpoint) {
    if (endpoint == null || endpoint.length() == 0) {
      return "/";
    }
    return endpoint.startsWith("/") ? endpoint : "/" + endpoint;
  }

  private static final class RegisteredDebugEndpoint {
    private final String method;
    private final DebugHttpHandler handler;

    private RegisteredDebugEndpoint(String method, DebugHttpHandler handler) {
      this.method = method;
      this.handler = handler;
    }
  }
}
