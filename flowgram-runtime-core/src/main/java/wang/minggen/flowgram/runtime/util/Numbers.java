package wang.minggen.flowgram.runtime.util;

/**
 * 运行时通用工具的核心类型。
 */
public final class Numbers {

  private Numbers() {
  }

  public static int toInt(Object value, int defaultValue) {
    if (value instanceof Number) {
      return ((Number) value).intValue();
    }
    if (value != null) {
      try {
        return Integer.parseInt(String.valueOf(value));
      } catch (NumberFormatException ignored) {
        return defaultValue;
      }
    }
    return defaultValue;
  }

  public static long toLong(Object value, long defaultValue) {
    if (value instanceof Number) {
      return ((Number) value).longValue();
    }
    if (value != null) {
      try {
        return Long.parseLong(String.valueOf(value));
      } catch (NumberFormatException ignored) {
        return defaultValue;
      }
    }
    return defaultValue;
  }
}
