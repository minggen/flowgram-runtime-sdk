package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.schema.FlowGramNodeDataAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HttpNodeExecutor implements NodeExecutor {
  private static final ObjectMapper MAPPER = new ObjectMapper();

  @Override
  public String type() {
    return RuntimeConstants.NODE_HTTP;
  }

  @Override
  public ExecutionResult execute(ExecutionContext context) throws Exception {
    ExpressionService expressionService = context.getExpressionService() == null
        ? new ExpressionService(RuntimeConstants.DEFAULT_SCRIPT_CACHE_SIZE)
        : context.getExpressionService();
    Map<String, Object> data = context.getNodeData();
    String url = url(data, context, expressionService);
    String method = method(data);
    Map<String, Object> params = FlowGramNodeDataAdapter.resolveObjectSource(data, "paramsSource",
        "paramsValues", context.getInputs(), context.getState(), expressionService);
    url = appendQuery(url, params);
    HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
    connection.setRequestMethod(method.toUpperCase());
    int timeout = FlowGramNodeDataAdapter.readInt(data, "timeout.timeout", 10000);
    connection.setConnectTimeout(timeout);
    connection.setReadTimeout(timeout);
    Map<String, Object> headers = FlowGramNodeDataAdapter.resolveObjectSource(data, "headersSource",
        RuntimeConstants.DATA_HEADERS + "Values", context.getInputs(), context.getState(), expressionService);
    applyHeaders(connection, headers);
    Object body = body(data, context, expressionService, connection);
    if (body != null) {
      connection.setDoOutput(true);
      byte[] bytes = body instanceof byte[]
          ? (byte[]) body
          : String.valueOf(body).getBytes(RuntimeConstants.DEFAULT_CHARSET);
      OutputStream output = connection.getOutputStream();
      try {
        output.write(bytes);
      } finally {
        output.close();
      }
    }

    int status = connection.getResponseCode();
    InputStream input = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
    Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
    outputs.put("status", status);
    outputs.put("statusCode", status);
    outputs.put(RuntimeConstants.DATA_BODY, read(input));
    outputs.put(RuntimeConstants.DATA_HEADERS, connection.getHeaderFields());
    connection.disconnect();
    return new ExecutionResult(outputs);
  }

  private String url(Map<String, Object> data, ExecutionContext context, ExpressionService expressionService) {
    Object configured = data.containsKey(RuntimeConstants.DATA_URL)
        ? data.get(RuntimeConstants.DATA_URL)
        : FlowGramNodeDataAdapter.read(data, "api.url");
    Object value = FlowGramNodeDataAdapter.resolveFlowValue(configured, context.getInputs(), context.getState(),
        expressionService);
    return value == null ? "" : String.valueOf(value);
  }

  private String method(Map<String, Object> data) {
    String method = data.containsKey(RuntimeConstants.DATA_METHOD)
        ? String.valueOf(data.get(RuntimeConstants.DATA_METHOD))
        : FlowGramNodeDataAdapter.readString(data, "api.method");
    return method == null || method.length() == 0 ? RuntimeConstants.DEFAULT_HTTP_METHOD : method;
  }

  @SuppressWarnings("unchecked")
  private Object body(Map<String, Object> data, ExecutionContext context, ExpressionService expressionService,
                      HttpURLConnection connection) throws Exception {
    Object legacy = data.get(RuntimeConstants.DATA_BODY);
    if (!(legacy instanceof Map)) {
      return legacy;
    }
    Map<String, Object> bodyConfig = (Map<String, Object>) legacy;
    Object source = bodyConfig.get("source");
    if (source instanceof Map && "ref".equals(((Map<?, ?>) source).get("mode"))) {
      Object value = FlowGramNodeDataAdapter.resolveFlowValue(((Map<?, ?>) source).get("ref"), context.getInputs(),
          context.getState(), expressionService);
      if (value != null && !(value instanceof Map)) {
        throw new IllegalArgumentException("body.source.ref must resolve to an object");
      }
      return serializeBody(bodyType(bodyConfig), value, connection);
    }
    String bodyType = bodyType(bodyConfig);
    if ("none".equals(bodyType)) {
      return null;
    }
    if ("JSON".equals(bodyType)) {
      Object json = FlowGramNodeDataAdapter.resolveFlowValue(bodyConfig.get("json"), context.getInputs(),
          context.getState(), expressionService);
      connection.setRequestProperty(RuntimeConstants.HTTP_CONTENT_TYPE, RuntimeConstants.JSON_CONTENT_TYPE);
      return json == null ? null : String.valueOf(json);
    }
    if ("raw-text".equals(bodyType)) {
      Object raw = FlowGramNodeDataAdapter.resolveFlowValue(bodyConfig.get("rawText"), context.getInputs(),
          context.getState(), expressionService);
      return raw == null ? null : String.valueOf(raw);
    }
    if ("x-www-form-urlencoded".equals(bodyType)) {
      Map<String, Object> values = FlowGramNodeDataAdapter.resolveInputsValues(bodyConfig.get("xWwwFormUrlencodedValues"),
          context.getInputs(), context.getState(), expressionService);
      connection.setRequestProperty(RuntimeConstants.HTTP_CONTENT_TYPE, "application/x-www-form-urlencoded");
      return encode(values);
    }
    if ("form-data".equals(bodyType)) {
      Map<String, Object> values = FlowGramNodeDataAdapter.resolveInputsValues(bodyConfig.get("formDataValues"),
          context.getInputs(), context.getState(), expressionService);
      connection.setRequestProperty(RuntimeConstants.HTTP_CONTENT_TYPE, "application/x-www-form-urlencoded");
      return encode(values);
    }
    return null;
  }

  private String bodyType(Map<String, Object> bodyConfig) {
    Object bodyType = bodyConfig.get("bodyType");
    return bodyType == null ? "none" : String.valueOf(bodyType);
  }

  @SuppressWarnings("unchecked")
  private Object serializeBody(String bodyType, Object value, HttpURLConnection connection) throws Exception {
    if (value == null || "none".equals(bodyType)) {
      return null;
    }
    if ("JSON".equals(bodyType)) {
      connection.setRequestProperty(RuntimeConstants.HTTP_CONTENT_TYPE, RuntimeConstants.JSON_CONTENT_TYPE);
      return MAPPER.writeValueAsString(value);
    }
    if ("x-www-form-urlencoded".equals(bodyType) || "form-data".equals(bodyType)) {
      connection.setRequestProperty(RuntimeConstants.HTTP_CONTENT_TYPE, "application/x-www-form-urlencoded");
      return encode((Map<String, Object>) value);
    }
    return String.valueOf(value);
  }

  private String appendQuery(String url, Map<String, Object> params) throws Exception {
    if (params == null || params.isEmpty()) {
      return url;
    }
    return url + (url.indexOf('?') >= 0 ? "&" : "?") + encode(params);
  }

  private String encode(Map<String, Object> values) throws Exception {
    StringBuilder builder = new StringBuilder();
    for (Map.Entry<String, Object> entry : values.entrySet()) {
      if (builder.length() > 0) {
        builder.append('&');
      }
      builder.append(URLEncoder.encode(entry.getKey(), RuntimeConstants.DEFAULT_CHARSET));
      builder.append('=');
      builder.append(URLEncoder.encode(entry.getValue() == null ? "" : String.valueOf(entry.getValue()),
          RuntimeConstants.DEFAULT_CHARSET));
    }
    return builder.toString();
  }

  @SuppressWarnings("unchecked")
  private void applyHeaders(HttpURLConnection connection, Object headers) {
    if (!(headers instanceof Map)) {
      return;
    }
    Map<Object, Object> headerMap = (Map<Object, Object>) headers;
    for (Map.Entry<Object, Object> entry : headerMap.entrySet()) {
      Object value = entry.getValue();
      if (value instanceof List && !((List<?>) value).isEmpty()) {
        connection.setRequestProperty(String.valueOf(entry.getKey()), String.valueOf(((List<?>) value).get(0)));
      } else if (value != null) {
        connection.setRequestProperty(String.valueOf(entry.getKey()), String.valueOf(value));
      }
    }
  }

  private String read(InputStream input) throws Exception {
    if (input == null) {
      return "";
    }
    BufferedReader reader = new BufferedReader(new InputStreamReader(input, RuntimeConstants.DEFAULT_CHARSET));
    try {
      StringBuilder builder = new StringBuilder();
      String line;
      while ((line = reader.readLine()) != null) {
        if (builder.length() > 0) {
          builder.append('\n');
        }
        builder.append(line);
      }
      return builder.toString();
    } finally {
      reader.close();
    }
  }
}
