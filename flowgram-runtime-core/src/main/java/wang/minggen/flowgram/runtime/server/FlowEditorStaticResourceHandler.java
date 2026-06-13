package wang.minggen.flowgram.runtime.server;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.core.RuntimeDefaults;
import com.sun.net.httpserver.HttpExchange;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * FlowGram Runtime 的核心类型。
 */
final class FlowEditorStaticResourceHandler {
  private final DebugServerConfig config;
  private final ApiResponseWriter writer;

  FlowEditorStaticResourceHandler(DebugServerConfig config, ApiResponseWriter writer) {
    this.config = config;
    this.writer = writer;
  }

  void write(HttpExchange exchange) throws IOException {
    String relative = relativePath(exchange);
    if (relative.length() == 0 || relative.indexOf('.') < 0) {
      relative = RuntimeConstants.FLOW_EDITOR_INDEX;
    }
    if (relative.contains("..") || relative.startsWith("/")) {
      writer.writePlain(exchange, RuntimeConstants.HTTP_NOT_FOUND, "text/plain; charset=utf-8", "Not found");
      return;
    }
    String resourcePath = config.getFlowEditorResourceRoot() + "/" + relative;
    InputStream input = Thread.currentThread().getContextClassLoader().getResourceAsStream(resourcePath);
    if (input == null) {
      writer.writePlain(exchange, RuntimeConstants.HTTP_NOT_FOUND, "text/plain; charset=utf-8", "Not found");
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
    HttpExchangeUtils.addCorsHeaders(exchange);
    exchange.getResponseHeaders().set(RuntimeConstants.HTTP_CONTENT_TYPE, contentType(relative));
    exchange.sendResponseHeaders(RuntimeConstants.HTTP_OK, bytes.length);
    OutputStream output = exchange.getResponseBody();
    try {
      output.write(bytes);
    } finally {
      output.close();
    }
  }

  private String relativePath(HttpExchange exchange) {
    String requestPath = exchange.getRequestURI().getPath();
    String flowPath = config.getFlowEditorPath();
    String relative = requestPath.length() <= flowPath.length() ? "" : requestPath.substring(flowPath.length());
    if (relative.startsWith("/")) {
      relative = relative.substring(1);
    }
    return relative;
  }

  private byte[] readAll(InputStream input) throws IOException {
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    byte[] buffer = new byte[RuntimeDefaults.STATIC_RESOURCE_BUFFER_BYTES];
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
}
