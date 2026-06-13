package wang.minggen.flowgram.runtime.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;

/**
 * 运行时通用工具的核心类型。
 */
public final class Jsons {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final TypeReference<Map<String, Object>> MAP_TYPE =
      new TypeReference<Map<String, Object>>() {
      };

  private Jsons() {
  }

  public static ObjectMapper mapper() {
    return MAPPER;
  }

  public static Map<String, Object> readMap(String value) throws IOException {
    return value == null ? Maps.emptyLinkedMap() : MAPPER.readValue(value, MAP_TYPE);
  }

  public static <T> T readObject(String value, Class<T> type) throws IOException {
    return MAPPER.readValue(value, type);
  }

  public static <T> T convert(Object value, Class<T> type) {
    return MAPPER.convertValue(value, type);
  }

  public static String toJson(Object value) throws IOException {
    return MAPPER.writeValueAsString(value);
  }
}
