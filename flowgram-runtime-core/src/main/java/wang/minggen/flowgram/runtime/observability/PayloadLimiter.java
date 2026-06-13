package wang.minggen.flowgram.runtime.observability;

import wang.minggen.flowgram.runtime.util.Jsons;
import wang.minggen.flowgram.runtime.util.Maps;

import java.util.Map;

/**
 * FlowGram Runtime 的核心类型。
 */
final class PayloadLimiter {
  private final ObservabilityOptions options;

  PayloadLimiter(ObservabilityOptions options) {
    this.options = options == null ? ObservabilityOptions.defaults() : options;
  }

  Object limit(Object value) {
    if (value == null || options.getMaxPayloadBytes() <= 0) {
      return value;
    }
    String json;
    try {
      json = Jsons.toJson(value);
    } catch (Exception exception) {
      json = String.valueOf(value);
    }
    if (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= options.getMaxPayloadBytes()) {
      return value;
    }
    Map<String, Object> truncated = Maps.emptyLinkedMap();
    truncated.put("truncated", true);
    truncated.put("originalSize", json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
    truncated.put("preview", json.substring(0, Math.min(json.length(), options.getMaxPayloadBytes())));
    return truncated;
  }
}
