package wang.minggen.flowgram.runtime.node.builtin;

import java.util.Map;

/**
 * 内置节点执行器的核心类型。
 */
class HttpNodeConfig {
  private final String method;
  private final String url;
  private final Map<String, Object> headers;
  private final Map<String, Object> params;
  private final Object body;
  private final String bodyType;
  private final int timeout;
  private final int retryTimes;
  private final String preProcessScript;
  private final String postProcessScript;

  HttpNodeConfig(String method, String url, Map<String, Object> headers, Map<String, Object> params, Object body,
                 String bodyType, int timeout, int retryTimes, String preProcessScript, String postProcessScript) {
    this.method = method;
    this.url = url;
    this.headers = headers;
    this.params = params;
    this.body = body;
    this.bodyType = bodyType;
    this.timeout = timeout;
    this.retryTimes = retryTimes;
    this.preProcessScript = preProcessScript;
    this.postProcessScript = postProcessScript;
  }

  String getMethod() {
    return method;
  }

  String getUrl() {
    return url;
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

  String getBodyType() {
    return bodyType;
  }

  int getTimeout() {
    return timeout;
  }

  int getRetryTimes() {
    return retryTimes;
  }

  String getPreProcessScript() {
    return preProcessScript;
  }

  String getPostProcessScript() {
    return postProcessScript;
  }
}
