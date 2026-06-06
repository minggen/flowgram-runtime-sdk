package wang.minggen.flowgram.runtime.server;

import wang.minggen.flowgram.runtime.api.NodeRunInput;
import wang.minggen.flowgram.runtime.api.TaskRunInput;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.domain.validation.ValidationResult;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RuntimeDebugHttpServer {
  private final WorkflowRuntime runtime;
  private final ObjectMapper mapper = new ObjectMapper();
  private final HttpServer server;
  private final DebugServerConfig config;
  private final ExecutorService executorService;

  public RuntimeDebugHttpServer(WorkflowRuntime runtime, DebugServerConfig config) throws IOException {
    this.runtime = runtime;
    this.config = config;
    this.server = HttpServer.create(new InetSocketAddress(config.getHost(), config.getPort()), 0);
    this.executorService = Executors.newCachedThreadPool();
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

  private void bind() {
    server.createContext(path(RuntimeConstants.API_ENDPOINT_RUN), new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        if (!require(exchange, RuntimeConstants.HTTP_POST)) {
          return;
        }
        Map<String, Object> request = readMap(exchange.getRequestBody());
        WorkflowSchema schema = readSchema(request.get("schema"));
        Map<String, Object> inputs = mapper.convertValue(
            request.get("inputs"), new TypeReference<Map<String, Object>>() {
            });
        String taskID = runtime.run(new TaskRunInput(schema, inputs));
        Map<String, Object> response = new LinkedHashMap<String, Object>();
        response.put("taskID", taskID);
        write(exchange, response);
      }
    });
    server.createContext(path(RuntimeConstants.API_ENDPOINT_NODE_RUN), new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        if (!require(exchange, RuntimeConstants.HTTP_POST)) {
          return;
        }
        Map<String, Object> request = readMap(exchange.getRequestBody());
        WorkflowSchema schema = readSchema(request.get("schema"));
        Map<String, Object> inputs = mapper.convertValue(
            request.get("inputs"), new TypeReference<Map<String, Object>>() {
            });
        String taskID = runtime.runNode(new NodeRunInput(schema, String.valueOf(request.get("nodeID")), inputs));
        Map<String, Object> response = new LinkedHashMap<String, Object>();
        response.put("taskID", taskID);
        write(exchange, response);
      }
    });
    server.createContext(path(RuntimeConstants.API_ENDPOINT_RESULT), new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        if (!require(exchange, RuntimeConstants.HTTP_GET)) {
          return;
        }
        String taskID = query(exchange).get("taskID");
        Map<String, Object> response = new LinkedHashMap<String, Object>();
        try {
          response.put("taskID", taskID);
          response.put("outputs", runtime.awaitResult(taskID, config.getAwaitTimeoutMs()));
          write(exchange, response);
        } catch (Exception exception) {
          writeError(exchange, RuntimeConstants.HTTP_INTERNAL_ERROR, exception.getMessage());
        }
      }
    });
    server.createContext(path(RuntimeConstants.API_ENDPOINT_CANVAS_STATE), new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        if (!require(exchange, RuntimeConstants.HTTP_GET)) {
          return;
        }
        Map<String, String> query = query(exchange);
        String taskID = query.get("taskID");
        long sinceVersion = parseLong(query.get("sinceVersion"));
        write(exchange, runtime.canvasState(taskID, sinceVersion));
      }
    });
    server.createContext(path(RuntimeConstants.API_ENDPOINT_LOGS), new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        if (!require(exchange, RuntimeConstants.HTTP_GET)) {
          return;
        }
        Map<String, String> query = query(exchange);
        write(exchange, runtime.logs(query.get("taskID"), parseLong(query.get("sinceSequence"))));
      }
    });
    server.createContext(path(RuntimeConstants.API_ENDPOINT_EVENTS), new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        if (!require(exchange, RuntimeConstants.HTTP_GET)) {
          return;
        }
        Map<String, String> query = query(exchange);
        write(exchange, runtime.events(query.get("taskID"), parseLong(query.get("sinceSequence"))));
      }
    });
    server.createContext(path(RuntimeConstants.API_ENDPOINT_VALIDATE), new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        if (!require(exchange, RuntimeConstants.HTTP_POST)) {
          return;
        }
        Map<String, Object> request = readMap(exchange.getRequestBody());
        WorkflowSchema schema = readSchema(request.get("schema"));
        ValidationResult validation = runtime.validate(schema);
        write(exchange, validation);
      }
    });
    server.createContext(path(RuntimeConstants.API_ENDPOINT_REPORT), new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        if (!require(exchange, RuntimeConstants.HTTP_GET)) {
          return;
        }
        try {
          Map<String, String> query = query(exchange);
          write(exchange, runtime.report(query.get("taskID"), parseLong(query.get("sinceVersion")),
              parseLong(query.get("sinceSequence"))));
        } catch (Exception exception) {
          writeError(exchange, RuntimeConstants.HTTP_INTERNAL_ERROR, exception.getMessage());
        }
      }
    });
    server.createContext(path(RuntimeConstants.API_ENDPOINT_CANCEL), new HttpHandler() {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
        if (!require(exchange, RuntimeConstants.HTTP_POST)) {
          return;
        }
        Map<String, Object> request = readMap(exchange.getRequestBody());
        Map<String, Object> response = new LinkedHashMap<String, Object>();
        response.put("taskID", request.get("taskID"));
        response.put("cancelled", runtime.cancel(String.valueOf(request.get("taskID"))));
        write(exchange, response);
      }
    });
    if (config.isFlowEditorEnabled()) {
      server.createContext(config.getFlowEditorPath(), new HttpHandler() {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
          if (!require(exchange, RuntimeConstants.HTTP_GET)) {
            return;
          }
          writeFlowEditorResource(exchange);
        }
      });
    }
  }

  private String path(String endpoint) {
    return config.getContextPath() + endpoint;
  }

  private boolean require(HttpExchange exchange, String method) throws IOException {
    addCorsHeaders(exchange);
    if (RuntimeConstants.HTTP_OPTIONS.equalsIgnoreCase(exchange.getRequestMethod())) {
      exchange.sendResponseHeaders(RuntimeConstants.HTTP_NO_CONTENT, -1);
      exchange.close();
      return false;
    }
    if (!method.equalsIgnoreCase(exchange.getRequestMethod())) {
      writeError(exchange, RuntimeConstants.HTTP_METHOD_NOT_ALLOWED, "Method not allowed");
      return false;
    }
    return true;
  }

  private Map<String, Object> readMap(InputStream input) throws IOException {
    try {
      return mapper.readValue(input, new TypeReference<Map<String, Object>>() {
      });
    } finally {
      input.close();
    }
  }

  private WorkflowSchema readSchema(Object schema) throws IOException {
    if (schema instanceof String) {
      return mapper.readValue(String.valueOf(schema), WorkflowSchema.class);
    }
    return mapper.convertValue(schema, WorkflowSchema.class);
  }

  private Map<String, String> query(HttpExchange exchange) throws IOException {
    Map<String, String> result = new LinkedHashMap<String, String>();
    String rawQuery = exchange.getRequestURI().getRawQuery();
    if (rawQuery == null || rawQuery.length() == 0) {
      return result;
    }
    for (String part : rawQuery.split("&")) {
      String[] pair = part.split("=", 2);
      String key = URLDecoder.decode(pair[0], RuntimeConstants.DEFAULT_CHARSET);
      String value = pair.length == 2 ? URLDecoder.decode(pair[1], RuntimeConstants.DEFAULT_CHARSET) : "";
      result.put(key, value);
    }
    return result;
  }

  private long parseLong(String value) {
    if (value == null || value.length() == 0) {
      return 0L;
    }
    return Long.parseLong(value);
  }

  private void writeFlowEditorResource(HttpExchange exchange) throws IOException {
    String requestPath = exchange.getRequestURI().getPath();
    String flowPath = config.getFlowEditorPath();
    String relative = requestPath.length() <= flowPath.length() ? "" : requestPath.substring(flowPath.length());
    if (relative.startsWith("/")) {
      relative = relative.substring(1);
    }
    if (relative.length() == 0 || relative.indexOf('.') < 0) {
      relative = RuntimeConstants.FLOW_EDITOR_INDEX;
    }
    if (relative.contains("..") || relative.startsWith("/")) {
      writePlain(exchange, RuntimeConstants.HTTP_NOT_FOUND, "text/plain; charset=utf-8", "Not found");
      return;
    }
    String resourcePath = config.getFlowEditorResourceRoot() + "/" + relative;
    InputStream input = Thread.currentThread().getContextClassLoader().getResourceAsStream(resourcePath);
    if (input == null) {
      writePlain(exchange, RuntimeConstants.HTTP_NOT_FOUND, "text/plain; charset=utf-8", "Not found");
      return;
    }
    byte[] bytes;
    try {
      bytes = readAll(input);
    } finally {
      input.close();
    }
    if (RuntimeConstants.FLOW_EDITOR_INDEX.equals(relative)) {
      bytes = withFlowEditorBase(bytes);
    }
    addCorsHeaders(exchange);
    exchange.getResponseHeaders().set(RuntimeConstants.HTTP_CONTENT_TYPE, contentType(relative));
    exchange.sendResponseHeaders(RuntimeConstants.HTTP_OK, bytes.length);
    OutputStream output = exchange.getResponseBody();
    try {
      output.write(bytes);
    } finally {
      output.close();
    }
  }

  private byte[] readAll(InputStream input) throws IOException {
    java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
    byte[] buffer = new byte[4096];
    int read;
    while ((read = input.read(buffer)) >= 0) {
      output.write(buffer, 0, read);
    }
    return output.toByteArray();
  }

  private String contentType(String path) {
    Map<String, String> types = new HashMap<String, String>();
    types.put(".html", "text/html; charset=utf-8");
    types.put(".js", "application/javascript; charset=utf-8");
    types.put(".css", "text/css; charset=utf-8");
    types.put(".json", RuntimeConstants.JSON_CONTENT_TYPE);
    types.put(".svg", "image/svg+xml");
    types.put(".png", "image/png");
    types.put(".jpg", "image/jpeg");
    types.put(".jpeg", "image/jpeg");
    types.put(".webp", "image/webp");
    types.put(".ico", "image/x-icon");
    for (Map.Entry<String, String> entry : types.entrySet()) {
      if (path.endsWith(entry.getKey())) {
        return entry.getValue();
      }
    }
    return "application/octet-stream";
  }

  private byte[] withFlowEditorBase(byte[] bytes) throws IOException {
    String html = new String(bytes, RuntimeConstants.DEFAULT_CHARSET);
    if (html.indexOf("<base ") >= 0 || html.indexOf("<head>") < 0) {
      return bytes;
    }
    String baseHref = config.getFlowEditorPath();
    if (!baseHref.endsWith("/")) {
      baseHref = baseHref + "/";
    }
    return html.replace("<head>", "<head><base href=\"" + baseHref + "\">")
        .getBytes(RuntimeConstants.DEFAULT_CHARSET);
  }

  private void write(HttpExchange exchange, Object value) throws IOException {
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put("success", true);
    response.put("data", value);
    byte[] bytes = mapper.writeValueAsBytes(response);
    addCorsHeaders(exchange);
    exchange.getResponseHeaders().set(RuntimeConstants.HTTP_CONTENT_TYPE, RuntimeConstants.JSON_CONTENT_TYPE);
    exchange.sendResponseHeaders(RuntimeConstants.HTTP_OK, bytes.length);
    OutputStream output = exchange.getResponseBody();
    try {
      output.write(bytes);
    } finally {
      output.close();
    }
  }

  private void writeError(HttpExchange exchange, int code, String message) throws IOException {
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put("success", false);
    response.put("code", code);
    response.put("message", message);
    byte[] bytes = mapper.writeValueAsBytes(response);
    addCorsHeaders(exchange);
    exchange.getResponseHeaders().set(RuntimeConstants.HTTP_CONTENT_TYPE, RuntimeConstants.JSON_CONTENT_TYPE);
    exchange.sendResponseHeaders(code, bytes.length);
    OutputStream output = exchange.getResponseBody();
    try {
      output.write(bytes);
    } finally {
      output.close();
    }
  }

  private void writePlain(HttpExchange exchange, int code, String contentType, String message) throws IOException {
    byte[] bytes = message.getBytes(RuntimeConstants.DEFAULT_CHARSET);
    addCorsHeaders(exchange);
    exchange.getResponseHeaders().set(RuntimeConstants.HTTP_CONTENT_TYPE, contentType);
    exchange.sendResponseHeaders(code, bytes.length);
    OutputStream output = exchange.getResponseBody();
    try {
      output.write(bytes);
    } finally {
      output.close();
    }
  }

  private void addCorsHeaders(HttpExchange exchange) {
    exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
    exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
    exchange.getResponseHeaders().set("Access-Control-Allow-Headers",
        "Content-Type, Authorization, X-Requested-With, X-Flowgram-Run-Id");
    exchange.getResponseHeaders().set("Access-Control-Max-Age", "86400");
  }
}
