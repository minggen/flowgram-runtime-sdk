package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HttpNodeExecutor implements NodeExecutor {

  @Override
  public String type() {
    return RuntimeConstants.NODE_HTTP;
  }

  @Override
  public ExecutionResult execute(ExecutionContext context) throws Exception {
    String url = String.valueOf(context.getNodeData().get(RuntimeConstants.DATA_URL));
    String method = String.valueOf(context.getNodeData().containsKey(RuntimeConstants.DATA_METHOD)
        ? context.getNodeData().get(RuntimeConstants.DATA_METHOD)
        : RuntimeConstants.DEFAULT_HTTP_METHOD);
    HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
    connection.setRequestMethod(method.toUpperCase());
    applyHeaders(connection, context.getNodeData().get(RuntimeConstants.DATA_HEADERS));
    Object body = context.getNodeData().get(RuntimeConstants.DATA_BODY);
    if (body != null) {
      connection.setDoOutput(true);
      byte[] bytes = String.valueOf(body).getBytes(RuntimeConstants.DEFAULT_CHARSET);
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
    outputs.put(RuntimeConstants.DATA_BODY, read(input));
    outputs.put(RuntimeConstants.DATA_HEADERS, connection.getHeaderFields());
    connection.disconnect();
    return new ExecutionResult(outputs);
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
