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
  boolean flowEditorEnabled;
  String flowEditorPath;
  String flowEditorResourceRoot;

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

  public boolean isFlowEditorEnabled() {
    return flowEditorEnabled;
  }

  public String getFlowEditorPath() {
    if (flowEditorPath == null || flowEditorPath.length() == 0) {
      return RuntimeConstants.FLOW_EDITOR_PATH;
    }
    return flowEditorPath.startsWith("/") ? flowEditorPath : "/" + flowEditorPath;
  }

  public String getFlowEditorResourceRoot() {
    if (flowEditorResourceRoot == null || flowEditorResourceRoot.length() == 0) {
      return RuntimeConstants.FLOW_EDITOR_RESOURCE_ROOT;
    }
    String root = flowEditorResourceRoot.startsWith("/")
        ? flowEditorResourceRoot.substring(1)
        : flowEditorResourceRoot;
    return root.endsWith("/") ? root.substring(0, root.length() - 1) : root;
  }
}
