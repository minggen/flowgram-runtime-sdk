package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.util.Maps;
import wang.minggen.flowgram.runtime.util.Strings;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 内置节点执行器的核心类型。
 */
class HttpRequestFactory {
  private static final Set<String> METHODS_ALLOWING_BODY = new HashSet<String>(
      Arrays.asList("POST", "PUT", "PATCH", "DELETE"));

  HttpRequestData create(HttpNodeConfig config, Map<String, Object> preProcessOverrides) throws Exception {
    Map<String, Object> request = detail(config);
    if (preProcessOverrides != null) {
      request.putAll(preProcessOverrides);
    }
    String method = String.valueOf(request.get("method")).toUpperCase();
    String url = String.valueOf(request.get("url"));
    if (Strings.isBlank(url)) {
      throw new IllegalArgumentException("HTTP 节点 URL 不能为空");
    }
    Map<String, Object> params = Maps.getMap(request.get("params"));
    url = appendQuery(url, params);
    Map<String, Object> headers = Maps.getMap(request.get("headers"));
    Object body = request.get(RuntimeConstants.DATA_BODY);
    String bodyType = String.valueOf(request.get("bodyType"));
    if (HttpNodeConstants.BODY_TYPE_FORM_DATA.equals(bodyType) && body instanceof Map) {
      String boundary = "----flowgram-" + System.nanoTime();
      body = multipartBody(Maps.cast(body), boundary);
      ensureHeader(headers, HttpNodeConstants.HEADER_CONTENT_TYPE,
          HttpNodeConstants.CONTENT_TYPE_MULTIPART_PREFIX + boundary);
    } else {
      ensureContentType(headers, bodyType, body);
    }
    return new HttpRequestData(method, uri(url), headers, params, body,
        wang.minggen.flowgram.runtime.util.Numbers.toInt(request.get("timeout"), config.getTimeout()),
        wang.minggen.flowgram.runtime.util.Numbers.toInt(request.get("retryTimes"), config.getRetryTimes()));
  }

  Map<String, Object> detail(HttpNodeConfig config) {
    Map<String, Object> request = Maps.emptyLinkedMap();
    request.put("method", config.getMethod());
    request.put("url", config.getUrl());
    request.put("headers", Maps.copy(config.getHeaders()));
    request.put("params", Maps.copy(config.getParams()));
    request.put(RuntimeConstants.DATA_BODY, config.getBody());
    request.put("bodyType", config.getBodyType());
    request.put("timeout", config.getTimeout());
    request.put("retryTimes", config.getRetryTimes());
    return request;
  }

  Map<String, Object> detail(HttpRequestData request) {
    Map<String, Object> detail = Maps.emptyLinkedMap();
    detail.put("method", request.getMethod());
    detail.put("url", request.getUri().toString());
    detail.put("headers", request.getHeaders() == null ? Maps.emptyLinkedMap() : request.getHeaders());
    detail.put("params", request.getParams() == null ? Maps.emptyLinkedMap() : request.getParams());
    detail.put(RuntimeConstants.DATA_BODY, request.getBody());
    return detail;
  }

  static boolean allowsRequestBody(String method) {
    return METHODS_ALLOWING_BODY.contains(method);
  }

  static String encode(Map<String, Object> values) throws Exception {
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
      if (uri.getHost() == null || Strings.isBlank(uri.getHost())) {
        throw new IllegalArgumentException("HTTP 节点 URL 缺少 host 或格式非法: " + url);
      }
      return uri;
    } catch (URISyntaxException exception) {
      throw new IllegalArgumentException("HTTP 节点 URL 格式非法: " + url, exception);
    }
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
      removeHeader(headers, HttpNodeConstants.HEADER_CONTENT_TYPE);
      return;
    }
    if (HttpNodeConstants.BODY_TYPE_JSON.equals(bodyType)) {
      ensureHeader(headers, HttpNodeConstants.HEADER_CONTENT_TYPE, HttpNodeConstants.CONTENT_TYPE_JSON);
    } else if (HttpNodeConstants.BODY_TYPE_RAW_TEXT.equals(bodyType)) {
      ensureHeader(headers, HttpNodeConstants.HEADER_CONTENT_TYPE, HttpNodeConstants.CONTENT_TYPE_TEXT);
    } else if (HttpNodeConstants.BODY_TYPE_FORM_URLENCODED.equals(bodyType)) {
      ensureHeader(headers, HttpNodeConstants.HEADER_CONTENT_TYPE, HttpNodeConstants.CONTENT_TYPE_FORM_URLENCODED);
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
}
