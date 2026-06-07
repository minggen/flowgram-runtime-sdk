package wang.minggen.flowgram.runtime.server;

import java.util.Collections;
import java.util.Map;

public final class DebugHttpRequest {
  private final Map<String, String> query;
  private final Map<String, Object> body;

  DebugHttpRequest(Map<String, String> query, Map<String, Object> body) {
    this.query = query == null ? Collections.<String, String>emptyMap() : query;
    this.body = body == null ? Collections.<String, Object>emptyMap() : body;
  }

  public Map<String, String> getQuery() {
    return query;
  }

  public Map<String, Object> getBody() {
    return body;
  }
}

