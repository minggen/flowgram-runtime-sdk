package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.util.Maps;

import org.apache.http.Header;
import org.apache.http.HttpEntity;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpDelete;
import org.apache.http.client.methods.HttpEntityEnclosingRequestBase;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpHead;
import org.apache.http.client.methods.HttpPatch;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpPut;
import org.apache.http.client.methods.HttpRequestBase;
import org.apache.http.client.methods.HttpUriRequest;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.apache.http.util.EntityUtils;

import java.io.IOException;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ApacheRuntimeHttpClient implements RuntimeHttpClient {
  private static final String DEFAULT_USER_AGENT = "flowgram-runtime/1.0";
  private static final String DEFAULT_ACCEPT = "*/*";

  private final PoolingHttpClientConnectionManager connectionManager;
  private final CloseableHttpClient client;
  private final HttpClientOptions options;

  public ApacheRuntimeHttpClient() {
    this(HttpClientOptions.defaults());
  }

  public ApacheRuntimeHttpClient(HttpClientOptions options) {
    this.options = options == null ? HttpClientOptions.defaults() : options;
    this.connectionManager = new PoolingHttpClientConnectionManager();
    this.connectionManager.setMaxTotal(this.options.getMaxTotal());
    this.connectionManager.setDefaultMaxPerRoute(this.options.getMaxPerRoute());
    this.client = HttpClients.custom()
        .setConnectionManager(connectionManager)
        .disableAutomaticRetries()
        .build();
  }

  @Override
  public Map<String, Object> execute(HttpRequestData request) throws IOException {
    try {
      return executeHttp(request);
    } catch (SocketException exception) {
      throw httpFailure(request, "服务端在返回响应前断开连接", exception);
    } catch (IOException exception) {
      throw httpFailure(request, "请求或读取响应失败", exception);
    }
  }

  @Override
  public void close() throws IOException {
    client.close();
    connectionManager.close();
  }

  private Map<String, Object> executeHttp(HttpRequestData request) throws IOException {
    validateRequestTarget(request.getUri());
    int attempts = Math.max(1, request.getRetryTimes() + 1);
    IOException lastException = null;
    for (int attempt = 0; attempt < attempts; attempt++) {
      try {
        HttpUriRequest httpRequest = httpRequest(request);
        CloseableHttpResponse response = client.execute(httpRequest);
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
      }
    }
    throw lastException == null ? new IOException("HTTP 请求失败") : lastException;
  }

  private HttpUriRequest httpRequest(HttpRequestData request) {
    String method = request.getMethod();
    HttpRequestBase httpRequest;
    if (request.getBody() != null && HttpRequestFactory.allowsRequestBody(method)) {
      HttpEntityEnclosingRequestBase entityRequest = entityRequest(method, request.getUri());
      entityRequest.setEntity(new StringEntity(String.valueOf(request.getBody()), RuntimeConstants.DEFAULT_CHARSET));
      httpRequest = entityRequest;
    } else if (RuntimeConstants.HTTP_GET.equals(method)) {
      httpRequest = new HttpGet(request.getUri());
    } else if (RuntimeConstants.HTTP_POST.equals(method)) {
      httpRequest = new HttpPost(request.getUri());
    } else if ("PUT".equals(method)) {
      httpRequest = new HttpPut(request.getUri());
    } else if ("DELETE".equals(method)) {
      httpRequest = new HttpDelete(request.getUri());
    } else if ("PATCH".equals(method)) {
      httpRequest = new HttpPatch(request.getUri());
    } else if ("HEAD".equals(method)) {
      httpRequest = new HttpHead(request.getUri());
    } else {
      throw new IllegalArgumentException("HTTP 节点暂不支持请求方法: " + method);
    }
    httpRequest.setConfig(requestConfig(request));
    httpRequest.setHeader(HttpNodeConstants.HEADER_USER_AGENT, DEFAULT_USER_AGENT);
    httpRequest.setHeader(HttpNodeConstants.HEADER_ACCEPT, DEFAULT_ACCEPT);
    applyHeaders(httpRequest, request.getHeaders());
    return httpRequest;
  }

  private RequestConfig requestConfig(HttpRequestData request) {
    return RequestConfig.custom()
        .setConnectTimeout(request.getTimeout())
        .setSocketTimeout(request.getTimeout())
        .setConnectionRequestTimeout(request.getTimeout())
        .setRedirectsEnabled(false)
        .build();
  }

  private void validateRequestTarget(URI uri) {
    if (uri == null || uri.getScheme() == null
        || (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme()))) {
      throw new IllegalArgumentException("HTTP 节点仅支持 http/https URL: "
          + (uri == null ? "" : uri.getScheme()));
    }
    if (uri.getHost() == null || uri.getHost().trim().length() == 0) {
      throw new IllegalArgumentException("HTTP 节点 URL 缺少 host 或格式非法: " + uri);
    }
    if (options.isAllowPrivateNetwork()) {
      return;
    }
    InetAddress[] addresses;
    try {
      addresses = InetAddress.getAllByName(uri.getHost());
    } catch (UnknownHostException exception) {
      throw new IllegalArgumentException("HTTP 节点无法解析 URL host: " + uri.getHost(), exception);
    }
    for (InetAddress address : addresses) {
      if (unsafeAddress(address)) {
        throw new IllegalArgumentException("HTTP 节点禁止访问不安全地址: " + uri.getHost());
      }
    }
  }

  private boolean unsafeAddress(InetAddress address) {
    return address.isAnyLocalAddress()
        || address.isLoopbackAddress()
        || address.isLinkLocalAddress()
        || address.isSiteLocalAddress()
        || address.isMulticastAddress()
        || privateIpv4Range(address)
        || uniqueLocalIpv6Range(address);
  }

  private boolean privateIpv4Range(InetAddress address) {
    byte[] bytes = address.getAddress();
    if (bytes.length != 4) {
      return false;
    }
    int first = bytes[0] & 0xff;
    int second = bytes[1] & 0xff;
    return first == 10
        || (first == 172 && second >= 16 && second <= 31)
        || (first == 192 && second == 168)
        || (first == 100 && second >= 64 && second <= 127)
        || (first == 169 && second == 254)
        || first == 0
        || first >= 224;
  }

  private boolean uniqueLocalIpv6Range(InetAddress address) {
    byte[] bytes = address.getAddress();
    if (bytes.length != 16) {
      return false;
    }
    int first = bytes[0] & 0xff;
    return (first & 0xfe) == 0xfc;
  }

  private HttpEntityEnclosingRequestBase entityRequest(final String method, URI uri) {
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

  private Map<String, Object> responseDetail(int status, String body, Map<String, Object> headers) {
    Map<String, Object> response = Maps.emptyLinkedMap();
    response.put(HttpNodeConstants.OUTPUT_STATUS, status);
    response.put(HttpNodeConstants.OUTPUT_STATUS_CODE, status);
    response.put(RuntimeConstants.DATA_BODY, body);
    response.put(RuntimeConstants.DATA_HEADERS, headers);
    return response;
  }

  private Map<String, Object> headerFields(Header[] fields) {
    Map<String, Object> headers = Maps.emptyLinkedMap();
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

  private IllegalStateException httpFailure(HttpRequestData request, String message, Exception exception) {
    return new IllegalStateException(
        "HTTP 节点请求失败: " + message + "，method=" + request.getMethod().toUpperCase()
            + "，url=" + request.getUri(),
        exception);
  }
}
