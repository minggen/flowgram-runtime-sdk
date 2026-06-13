package wang.minggen.flowgram.runtime.server;

import lombok.Getter;

import java.util.Collections;
import java.util.Map;

/**
 * 调试 HTTP 服务的请求对象。
 */
@Getter
public final class DebugHttpRequest {
  private final Map<String, String> query;
  private final Map<String, Object> body;

  DebugHttpRequest(Map<String, String> query, Map<String, Object> body) {
    this.query = query == null ? Collections.<String, String>emptyMap() : query;
    this.body = body == null ? Collections.<String, Object>emptyMap() : body;
  }
}
