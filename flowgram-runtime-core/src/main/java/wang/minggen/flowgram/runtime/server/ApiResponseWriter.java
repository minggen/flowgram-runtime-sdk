package wang.minggen.flowgram.runtime.server;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.util.Jsons;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * FlowGram Runtime 的核心类型。
 */
final class ApiResponseWriter {

  void write(HttpExchange exchange, Object value) throws IOException {
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put("success", true);
    response.put("data", value);
    writeJson(exchange, RuntimeConstants.HTTP_OK, response);
  }

  void writeError(HttpExchange exchange, int code, String message) throws IOException {
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put("success", false);
    response.put("code", code);
    response.put("message", message);
    writeJson(exchange, code, response);
  }

  void writePlain(HttpExchange exchange, int code, String contentType, String message) throws IOException {
    byte[] bytes = message.getBytes(RuntimeConstants.DEFAULT_CHARSET);
    HttpExchangeUtils.addCorsHeaders(exchange);
    exchange.getResponseHeaders().set(RuntimeConstants.HTTP_CONTENT_TYPE, contentType);
    exchange.sendResponseHeaders(code, bytes.length);
    writeBody(exchange, bytes);
  }

  private void writeJson(HttpExchange exchange, int code, Object response) throws IOException {
    byte[] bytes = Jsons.mapper().writeValueAsBytes(response);
    HttpExchangeUtils.addCorsHeaders(exchange);
    exchange.getResponseHeaders().set(RuntimeConstants.HTTP_CONTENT_TYPE, RuntimeConstants.JSON_CONTENT_TYPE);
    exchange.sendResponseHeaders(code, bytes.length);
    writeBody(exchange, bytes);
  }

  private void writeBody(HttpExchange exchange, byte[] bytes) throws IOException {
    OutputStream output = exchange.getResponseBody();
    try {
      output.write(bytes);
    } finally {
      output.close();
    }
  }
}
