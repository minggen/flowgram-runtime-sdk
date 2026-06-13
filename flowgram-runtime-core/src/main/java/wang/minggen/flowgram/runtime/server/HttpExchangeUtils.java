package wang.minggen.flowgram.runtime.server;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import wang.minggen.flowgram.runtime.util.Jsons;
import wang.minggen.flowgram.runtime.util.Strings;
import com.fasterxml.jackson.core.type.TypeReference;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * FlowGram Runtime 的核心类型。
 */
final class HttpExchangeUtils {
  private final ApiResponseWriter writer;

  HttpExchangeUtils(ApiResponseWriter writer) {
    this.writer = writer;
  }

  boolean require(HttpExchange exchange, String method) throws IOException {
    addCorsHeaders(exchange);
    if (RuntimeConstants.HTTP_OPTIONS.equalsIgnoreCase(exchange.getRequestMethod())) {
      exchange.sendResponseHeaders(RuntimeConstants.HTTP_NO_CONTENT, -1);
      exchange.close();
      return false;
    }
    if (!method.equalsIgnoreCase(exchange.getRequestMethod())) {
      writer.writeError(exchange, RuntimeConstants.HTTP_METHOD_NOT_ALLOWED, "Method not allowed");
      return false;
    }
    return true;
  }

  Map<String, Object> readMap(InputStream input) throws IOException {
    try {
      return Jsons.mapper().readValue(input, new TypeReference<Map<String, Object>>() {
      });
    } finally {
      input.close();
    }
  }

  WorkflowSchema readSchema(Object schema) throws IOException {
    if (schema instanceof String) {
      return Jsons.mapper().readValue(String.valueOf(schema), WorkflowSchema.class);
    }
    return Jsons.mapper().convertValue(schema, WorkflowSchema.class);
  }

  Map<String, Object> mapValue(Object value) {
    return Jsons.mapper().convertValue(value, new TypeReference<Map<String, Object>>() {
    });
  }

  Map<String, String> query(HttpExchange exchange) throws IOException {
    Map<String, String> result = new LinkedHashMap<String, String>();
    String rawQuery = exchange.getRequestURI().getRawQuery();
    if (Strings.isBlank(rawQuery)) {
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

  long parseLong(String value) {
    if (Strings.isBlank(value)) {
      return 0L;
    }
    return Long.parseLong(value);
  }

  static void addCorsHeaders(HttpExchange exchange) {
    exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
    exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
    exchange.getResponseHeaders().set("Access-Control-Allow-Headers",
        "Content-Type, Authorization, X-Requested-With, X-Flowgram-Run-Id");
    exchange.getResponseHeaders().set("Access-Control-Max-Age", "86400");
  }
}
