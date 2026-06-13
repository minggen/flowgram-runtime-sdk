package wang.minggen.flowgram.runtime.util;

/**
 * 运行时通用工具的核心类型。
 */
public final class Strings {

  private Strings() {
  }

  public static boolean isBlank(String value) {
    return value == null || value.trim().length() == 0;
  }

  public static boolean isNotBlank(String value) {
    return !isBlank(value);
  }

  public static String defaultIfBlank(String value, String defaultValue) {
    return isBlank(value) ? defaultValue : value;
  }
}
