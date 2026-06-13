package wang.minggen.flowgram.runtime.util;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 运行时通用工具的核心类型。
 */
public final class Maps {

  private Maps() {
  }

  public static Map<String, Object> emptyLinkedMap() {
    return new LinkedHashMap<String, Object>();
  }

  public static Map<String, Object> copy(Map<String, Object> value) {
    return value == null ? emptyLinkedMap() : new LinkedHashMap<String, Object>(value);
  }

  public static Map<String, Object> getMap(Object value) {
    return value instanceof Map ? cast(value) : emptyLinkedMap();
  }

  public static String getString(Map<String, Object> source, String key) {
    if (source == null) {
      return null;
    }
    Object value = source.get(key);
    return value == null ? null : String.valueOf(value);
  }

  public static int getInt(Map<String, Object> source, String key, int defaultValue) {
    return source == null ? defaultValue : Numbers.toInt(source.get(key), defaultValue);
  }

  @SuppressWarnings("unchecked")
  public static Map<String, Object> cast(Object value) {
    return value instanceof Map
        ? new LinkedHashMap<String, Object>((Map<String, Object>) value)
        : emptyLinkedMap();
  }
}
