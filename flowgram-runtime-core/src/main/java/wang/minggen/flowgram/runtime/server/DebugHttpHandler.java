package wang.minggen.flowgram.runtime.server;

/**
 * 调试 HTTP 服务的扩展契约。
 */
public interface DebugHttpHandler {
  Object handle(DebugHttpRequest request) throws Exception;
}

