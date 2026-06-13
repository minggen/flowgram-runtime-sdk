package wang.minggen.flowgram.runtime.node.builtin;

import java.net.URI;
import java.util.Map;

/**
 * 内置节点执行器的核心类型。
 */
class HttpRequestData {
  private final String method;
  private final URI uri;
  private final Map<String, Object> headers;
  private final Map<String, Object> params;
  private final Object body;
  private final int timeout;
  private final int retryTimes;

  HttpRequestData(String method, URI uri, Map<String, Object> headers, Map<String, Object> params, Object body,
                  int timeout, int retryTimes) {
    this.method = method;
    this.uri = uri;
    this.headers = headers;
    this.params = params;
    this.body = body;
    this.timeout = timeout;
    this.retryTimes = retryTimes;
  }

  String getMethod() {
    return method;
  }

  URI getUri() {
    return uri;
  }

  Map<String, Object> getHeaders() {
    return headers;
  }

  Map<String, Object> getParams() {
    return params;
  }

  Object getBody() {
    return body;
  }

  int getTimeout() {
    return timeout;
  }

  int getRetryTimes() {
    return retryTimes;
  }
}
