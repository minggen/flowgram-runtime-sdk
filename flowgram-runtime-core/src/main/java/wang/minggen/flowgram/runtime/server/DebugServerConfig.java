package wang.minggen.flowgram.runtime.server;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import lombok.Builder;
import lombok.Value;

/**
 * 调试 HTTP 服务的配置项。
 */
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

  /**
   * 未配置监听地址时默认只绑定本机，避免调试服务意外暴露到外部网络。
   */
  public String getHost() {
    return host == null || host.length() == 0 ? RuntimeConstants.LOCALHOST : host;
  }

  /**
   * 规范化 API 上下文路径，确保 HTTP 路由注册始终以斜杠开头。
   */
  public String getContextPath() {
    if (contextPath == null || contextPath.length() == 0) {
      return RuntimeConstants.API_RUNTIME_CONTEXT;
    }
    return contextPath.startsWith("/") ? contextPath : "/" + contextPath;
  }

  /**
   * 未配置等待超时时使用运行时默认值。
   */
  public long getAwaitTimeoutMs() {
    return awaitTimeoutMs <= 0L ? RuntimeConstants.DEFAULT_AWAIT_TIMEOUT_MS : awaitTimeoutMs;
  }

  /**
   * 规范化 FlowGram 编辑器访问路径，确保静态资源路由可以直接拼接。
   */
  public String getFlowEditorPath() {
    if (flowEditorPath == null || flowEditorPath.length() == 0) {
      return RuntimeConstants.FLOW_EDITOR_PATH;
    }
    return flowEditorPath.startsWith("/") ? flowEditorPath : "/" + flowEditorPath;
  }

  /**
   * 规范化 classpath 资源根路径，去掉首尾斜杠后交给资源处理器定位。
   */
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
