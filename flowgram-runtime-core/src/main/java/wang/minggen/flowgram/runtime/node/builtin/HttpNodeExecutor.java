package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.expression.ExpressionContext;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.schema.FlowGramNodeDataAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.Header;
import org.apache.http.HttpEntity;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpDelete;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpHead;
import org.apache.http.client.methods.HttpPatch;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpPut;
import org.apache.http.client.methods.HttpRequestBase;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.client.methods.HttpEntityEnclosingRequestBase;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.SocketException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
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
    Map<String, Object> request = request(data, context, expressionService);
    Object preProcessResult = runScript(script(data, "advanced.preProcessScript"), context, expressionService,
        scriptInputs(context, request, null));
    if (preProcessResult instanceof Map) {
      request.putAll(castMap(preProcessResult));
    }

    String method = String.valueOf(request.get("method")).toUpperCase();
    String url = String.valueOf(request.get("url"));
    if (url.trim().length() == 0) {
      throw new IllegalArgumentException("HTTP 节点 URL 不能为空");
    }
    Map<String, Object> params = objectValue(request.get("params"));
    url = appendQuery(url, params);
    URI uri = uri(url);
    Map<String, Object> headers = objectValue(request.get("headers"));
    Object body = request.get(RuntimeConstants.DATA_BODY);
    int timeout = intValue(request.get("timeout"), FlowGramNodeDataAdapter.readInt(data, "timeout.timeout", 10000));
    int retryTimes = FlowGramNodeDataAdapter.readInt(data, "timeout.retryTimes", 0);

    try {
      Map<String, Object> responseResult = executeHttp(method, uri, headers, body, timeout, retryTimes);
      int status = intValue(responseResult.get("statusCode"), 0);
      String responseBody = String.valueOf(responseResult.get(RuntimeConstants.DATA_BODY));
      Map<String, Object> responseHeaders = objectValue(responseResult.get(RuntimeConstants.DATA_HEADERS));
      Map<String, Object> response = responseDetail(status, responseBody, responseHeaders);
      Object postProcessResult = runScript(script(data, "advanced.postProcessScript"), context, expressionService,
          scriptInputs(context, requestDetail(method, uri.toString(), headers, params, body), response));
      Map<String, Object> postOutputs = Collections.emptyMap();
      if (postProcessResult instanceof Map) {
        Map<String, Object> postResultMap = castMap(postProcessResult);
        Object responseValue = postResultMap.get("response");
        if (responseValue instanceof Map) {
          response = new LinkedHashMap<String, Object>(castMap(responseValue));
        } else {
          response.putAll(postResultMap);
        }
        Object outputsValue = postResultMap.get("outputs");
        if (outputsValue instanceof Map) {
          postOutputs = new LinkedHashMap<String, Object>(castMap(outputsValue));
        }
      }
      Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
      outputs.put("status", status);
      outputs.put("statusCode", status);
      outputs.put(RuntimeConstants.DATA_BODY, response.get(RuntimeConstants.DATA_BODY));
      outputs.put(RuntimeConstants.DATA_HEADERS, response.get(RuntimeConstants.DATA_HEADERS));
      outputs.put("request", requestDetail(method, uri.toString(), headers, params, body));
      outputs.put("response", response);
      outputs.put("preProcessResult", preProcessResult);
      outputs.put("postProcessResult", postProcessResult);
      outputs.putAll(postOutputs);
      return new ExecutionResult(outputs);
    } catch (SocketException exception) {
      throw httpFailure(method, url, "服务端在返回响应前断开连接", exception);
    } catch (IOException exception) {
      throw httpFailure(method, url, "请求或读取响应失败", exception);
    }
  }

  private Map<String, Object> request(Map<String, Object> data, ExecutionContext context,
                                      ExpressionService expressionService) throws Exception {
    String method = method(data).toUpperCase();
    Map<String, Object> bodyConfig = objectValue(data.get(RuntimeConstants.DATA_BODY));
    String bodyType = bodyType(bodyConfig);
    Map<String, Object> headers = objectFromText(readText(data, "headersText"), context, expressionService);
    Object body = body(bodyConfig, bodyType, method, context, expressionService);
    if ("form-data".equals(bodyType) && body instanceof Map) {
      String boundary = "----flowgram-" + System.nanoTime();
      body = multipartBody(castMap(body), boundary);
      ensureHeader(headers, "Content-Type", "multipart/form-data; boundary=" + boundary);
    } else {
      ensureContentType(headers, bodyType, body);
    }
    Map<String, Object> request = new LinkedHashMap<String, Object>();
    request.put("method", method);
    request.put("url", url(data, context, expressionService));
    request.put("headers", headers);
    request.put("params", objectFromText(readText(data, "paramsText"), context, expressionService));
    request.put(RuntimeConstants.DATA_BODY, body);
    request.put("bodyType", bodyType);
    request.put("timeout", FlowGramNodeDataAdapter.readInt(data, "timeout.timeout", 10000));
    return request;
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

  private Object body(Map<String, Object> bodyConfig, String bodyType, String method, ExecutionContext context,
                      ExpressionService expressionService)
      throws Exception {
    if ("none".equals(bodyType) || !allowsRequestBody(method)) {
      return null;
    }
    if ("JSON".equals(bodyType)) {
      String value = renderText(bodyConfig.get("content"), context, expressionService);
      return value == null || value.trim().length() == 0 ? "{}" : value;
    }
    if ("raw-text".equals(bodyType)) {
      String value = renderText(bodyConfig.get("content"), context, expressionService);
      return value == null ? "" : value;
    }
    if ("x-www-form-urlencoded".equals(bodyType)) {
      return encode(objectFromText(bodyConfig.get("content"), context, expressionService));
    }
    if ("form-data".equals(bodyType)) {
      return objectFromText(bodyConfig.get("content"), context, expressionService);
    }
    return null;
  }

  private String bodyType(Map<String, Object> bodyConfig) {
    Object bodyType = bodyConfig.get("bodyType");
    return bodyType == null ? "none" : String.valueOf(bodyType);
  }

  private String appendQuery(String url, Map<String, Object> params) throws Exception {
    if (params == null || params.isEmpty()) {
      return url;
    }
    return url + (url.indexOf('?') >= 0 ? "&" : "?") + encode(params);
  }

  private URI uri(String url) {
    try {
      URI uri = new URI(url);
      String scheme = uri.getScheme();
      if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
        throw new IllegalArgumentException("HTTP 节点 URL 仅支持 http/https: " + url);
      }
      if (uri.getHost() == null || uri.getHost().trim().length() == 0) {
        throw new IllegalArgumentException("HTTP 节点 URL 缺少 host 或格式非法: " + url);
      }
      return uri;
    } catch (URISyntaxException exception) {
      throw new IllegalArgumentException("HTTP 节点 URL 格式非法: " + url, exception);
    }
  }

  private boolean allowsRequestBody(String method) {
    return "POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method) || "DELETE".equals(method);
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

  private String multipartBody(Map<String, Object> values, String boundary) {
    StringBuilder builder = new StringBuilder();
    for (Map.Entry<String, Object> entry : values.entrySet()) {
      builder.append("--").append(boundary).append("\r\n");
      builder.append("Content-Disposition: form-data; name=\"").append(entry.getKey()).append("\"\r\n\r\n");
      builder.append(entry.getValue() == null ? "" : String.valueOf(entry.getValue())).append("\r\n");
    }
    builder.append("--").append(boundary).append("--\r\n");
    return builder.toString();
  }

  private void ensureContentType(Map<String, Object> headers, String bodyType, Object body) {
    if (body == null) {
      removeHeader(headers, "Content-Type");
      return;
    }
    if ("JSON".equals(bodyType)) {
      ensureHeader(headers, "Content-Type", "application/json");
    } else if ("raw-text".equals(bodyType)) {
      ensureHeader(headers, "Content-Type", "text/plain");
    } else if ("x-www-form-urlencoded".equals(bodyType)) {
      ensureHeader(headers, "Content-Type", "application/x-www-form-urlencoded");
    }
  }

  private void ensureHeader(Map<String, Object> headers, String key, String value) {
    if (headerKey(headers, key) == null) {
      headers.put(key, value);
    }
  }

  private void removeHeader(Map<String, Object> headers, String key) {
    String existing = headerKey(headers, key);
    if (existing != null) {
      headers.remove(existing);
    }
  }

  private String headerKey(Map<String, Object> headers, String key) {
    for (String existing : headers.keySet()) {
      if (existing.equalsIgnoreCase(key)) {
        return existing;
      }
    }
    return null;
  }

  private Map<String, Object> executeHttp(String method, URI uri, Map<String, Object> headers, Object body,
                                          int timeout, int retryTimes) throws IOException {
    RequestConfig requestConfig = RequestConfig.custom()
        .setConnectTimeout(timeout)
        .setSocketTimeout(timeout)
        .setConnectionRequestTimeout(timeout)
        .setRedirectsEnabled(true)
        .build();
    int attempts = Math.max(1, retryTimes + 1);
    IOException lastException = null;
    for (int attempt = 0; attempt < attempts; attempt++) {
      CloseableHttpClient client = HttpClients.custom()
          .setDefaultRequestConfig(requestConfig)
          .disableAutomaticRetries()
          .build();
      try {
        HttpUriRequest request = httpRequest(method, uri, headers, body);
        CloseableHttpResponse response = client.execute(request);
        try {
          int status = response.getStatusLine().getStatusCode();
          HttpEntity entity = response.getEntity();
          String responseBody = entity == null
              ? ""
              : EntityUtils.toString(entity, RuntimeConstants.DEFAULT_CHARSET);
          return responseDetail(status, responseBody, headerFields(response.getAllHeaders()));
        } finally {
          response.close();
        }
      } catch (IOException exception) {
        lastException = exception;
        if (attempt == attempts - 1) {
          throw exception;
        }
      } finally {
        client.close();
      }
    }
    throw lastException == null ? new IOException("HTTP 请求失败") : lastException;
  }

  private HttpUriRequest httpRequest(String method, URI uri, Map<String, Object> headers, Object body) {
    HttpRequestBase request;
    if (body != null && allowsRequestBody(method)) {
      HttpEntityEnclosingRequestBase entityRequest = entityRequest(method, uri);
      entityRequest.setEntity(new StringEntity(String.valueOf(body), RuntimeConstants.DEFAULT_CHARSET));
      request = entityRequest;
    } else if ("GET".equals(method)) {
      request = new HttpGet(uri);
    } else if ("POST".equals(method)) {
      request = new HttpPost(uri);
    } else if ("PUT".equals(method)) {
      request = new HttpPut(uri);
    } else if ("DELETE".equals(method)) {
      request = new HttpDelete(uri);
    } else if ("PATCH".equals(method)) {
      request = new HttpPatch(uri);
    } else if ("HEAD".equals(method)) {
      request = new HttpHead(uri);
    } else {
      throw new IllegalArgumentException("HTTP 节点暂不支持请求方法: " + method);
    }
    request.setHeader("User-Agent", "flowgram-runtime/1.0");
    request.setHeader("Accept", "*/*");
    applyHeaders(request, headers);
    return request;
  }

  private HttpEntityEnclosingRequestBase entityRequest(String method, URI uri) {
    HttpEntityEnclosingRequestBase request = new HttpEntityEnclosingRequestBase() {
      @Override
      public String getMethod() {
        return method;
      }
    };
    request.setURI(uri);
    return request;
  }

  private void applyHeaders(HttpRequestBase request, Map<String, Object> headers) {
    for (Map.Entry<String, Object> entry : headers.entrySet()) {
      if (entry.getKey() == null || entry.getKey().trim().length() == 0) {
        continue;
      }
      Object value = entry.getValue();
      if (value instanceof List && !((List<?>) value).isEmpty()) {
        request.setHeader(String.valueOf(entry.getKey()), String.valueOf(((List<?>) value).get(0)));
      } else if (value != null) {
        request.setHeader(String.valueOf(entry.getKey()), String.valueOf(value));
      }
    }
  }

  private Map<String, Object> objectFromText(Object configured, ExecutionContext context,
                                             ExpressionService expressionService) throws Exception {
    String text = renderText(configured, context, expressionService);
    if (text == null || text.trim().length() == 0) {
      return new LinkedHashMap<String, Object>();
    }
    Object value = MAPPER.readValue(text, Object.class);
    if (!(value instanceof Map)) {
      throw new IllegalArgumentException("HTTP 节点 JSON 配置必须是对象: " + text);
    }
    return new LinkedHashMap<String, Object>(castMap(value));
  }

  private String renderText(Object configured, ExecutionContext context, ExpressionService expressionService) {
    if (configured instanceof String) {
      return expressionService.renderTemplate(String.valueOf(configured),
          new ExpressionContext(context.getInputs(), context.getState()));
    }
    Object value = FlowGramNodeDataAdapter.resolveFlowValue(configured, context.getInputs(), context.getState(),
        expressionService);
    return value == null ? null : String.valueOf(value);
  }

  private Object runScript(String script, ExecutionContext context, ExpressionService expressionService,
                           Map<String, Object> variables) {
    if (script == null || script.trim().length() == 0) {
      return null;
    }
    return expressionService.evaluate(script, new ExpressionContext(variables, context.getState()));
  }

  private Map<String, Object> scriptInputs(ExecutionContext context, Map<String, Object> request,
                                           Map<String, Object> response) {
    Map<String, Object> variables = new LinkedHashMap<String, Object>(context.getInputs());
    variables.put("request", request);
    variables.put("headers", request == null ? null : request.get("headers"));
    variables.put("params", request == null ? null : request.get("params"));
    variables.put(RuntimeConstants.DATA_BODY, request == null ? null : request.get(RuntimeConstants.DATA_BODY));
    if (response != null) {
      variables.put("response", response);
      variables.put("status", response.get("status"));
      variables.put("statusCode", response.get("statusCode"));
      variables.put("responseBody", response.get(RuntimeConstants.DATA_BODY));
      variables.put("responseHeaders", response.get(RuntimeConstants.DATA_HEADERS));
      variables.put("responseJson", parseJsonObject(response.get(RuntimeConstants.DATA_BODY)));
    }
    return variables;
  }

  private Object parseJsonObject(Object value) {
    if (value == null) {
      return null;
    }
    try {
      return MAPPER.readValue(String.valueOf(value), Object.class);
    } catch (Exception ignored) {
      return null;
    }
  }

  private String readText(Map<String, Object> data, String path) {
    Object value = FlowGramNodeDataAdapter.read(data, path);
    if (value == null) {
      return null;
    }
    if (value instanceof Map) {
      Object content = ((Map<?, ?>) value).get("content");
      return content == null ? null : String.valueOf(content);
    }
    return String.valueOf(value);
  }

  private String script(Map<String, Object> data, String path) {
    return readText(data, path);
  }

  private int intValue(Object value, int defaultValue) {
    if (value instanceof Number) {
      return ((Number) value).intValue();
    }
    if (value != null) {
      try {
        return Integer.parseInt(String.valueOf(value));
      } catch (NumberFormatException ignored) {
        return defaultValue;
      }
    }
    return defaultValue;
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> objectValue(Object value) {
    if (value instanceof Map) {
      return new LinkedHashMap<String, Object>((Map<String, Object>) value);
    }
    return new LinkedHashMap<String, Object>();
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> castMap(Object value) {
    return (Map<String, Object>) value;
  }

  private Map<String, Object> requestDetail(String method, String url, Map<String, Object> headers,
                                            Map<String, Object> params, Object body) {
    Map<String, Object> request = new LinkedHashMap<String, Object>();
    request.put("method", method);
    request.put("url", url);
    request.put("headers", headers == null ? new LinkedHashMap<String, Object>() : headers);
    request.put("params", params == null ? new LinkedHashMap<String, Object>() : params);
    request.put(RuntimeConstants.DATA_BODY, body);
    return request;
  }

  private Map<String, Object> responseDetail(int status, String body, Map<String, Object> headers) {
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put("status", status);
    response.put("statusCode", status);
    response.put(RuntimeConstants.DATA_BODY, body);
    response.put(RuntimeConstants.DATA_HEADERS, headers);
    return response;
  }

  private Map<String, Object> headerFields(Header[] fields) {
    Map<String, Object> headers = new LinkedHashMap<String, Object>();
    if (fields == null) {
      return headers;
    }
    for (Header header : fields) {
      if (header.getName() != null) {
        Object existing = headers.get(header.getName());
        if (existing instanceof List) {
          ((List<String>) existing).add(header.getValue());
        } else {
          List<String> values = new ArrayList<String>();
          values.add(header.getValue());
          headers.put(header.getName(), values);
        }
      }
    }
    return headers;
  }

  private IllegalStateException httpFailure(String method, String url, String message, Exception exception) {
    return new IllegalStateException(
        "HTTP 节点请求失败: " + message + "，method=" + method.toUpperCase() + "，url=" + url,
        exception);
  }

}
