package wang.minggen.flowgram.runtime.server;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class DebugServerConfig {
  String host;
  int port;
  String contextPath;
  long awaitTimeoutMs;

  public String getHost() {
    return host == null || host.length() == 0 ? RuntimeConstants.LOCALHOST : host;
  }

  public String getContextPath() {
    if (contextPath == null || contextPath.length() == 0) {
      return RuntimeConstants.API_RUNTIME_CONTEXT;
    }
    return contextPath.startsWith("/") ? contextPath : "/" + contextPath;
  }

  public long getAwaitTimeoutMs() {
    return awaitTimeoutMs <= 0L ? RuntimeConstants.DEFAULT_AWAIT_TIMEOUT_MS : awaitTimeoutMs;
  }
}
