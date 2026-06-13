package wang.minggen.flowgram.runtime.util;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class RuntimeUtilTest {

  @Test
  void stringHelpersHandleBlankValues() {
    assertThat(Strings.isBlank(null)).isTrue();
    assertThat(Strings.isBlank("  ")).isTrue();
    assertThat(Strings.isNotBlank("flow")).isTrue();
    assertThat(Strings.defaultIfBlank("", "fallback")).isEqualTo("fallback");
    assertThat(Strings.defaultIfBlank("value", "fallback")).isEqualTo("value");
  }

  @Test
  void numberHelpersParseObjectsSafely() {
    assertThat(Numbers.toInt("12", 0)).isEqualTo(12);
    assertThat(Numbers.toInt("bad", 7)).isEqualTo(7);
    assertThat(Numbers.toLong(9, 0L)).isEqualTo(9L);
    assertThat(Numbers.toLong(null, 3L)).isEqualTo(3L);
  }

  @Test
  void mapHelpersReturnLinkedCopiesAndDefaults() {
    Map<String, Object> source = new LinkedHashMap<String, Object>();
    source.put("name", "Ada");
    source.put("timeout", "100");

    Map<String, Object> copied = Maps.copy(source);
    copied.put("name", "Grace");

    assertThat(source).containsEntry("name", "Ada");
    assertThat(copied).containsEntry("name", "Grace");
    assertThat(Maps.getString(source, "name")).isEqualTo("Ada");
    assertThat(Maps.getInt(source, "timeout", 0)).isEqualTo(100);
    assertThat(Maps.getMap("bad")).isEmpty();
  }

  @Test
  void jsonHelpersRoundTripMaps() throws Exception {
    Map<String, Object> source = new LinkedHashMap<String, Object>();
    source.put("name", "Ada");

    String json = Jsons.toJson(source);
    Map<String, Object> parsed = Jsons.readMap(json);

    assertThat(parsed).containsEntry("name", "Ada");
  }

  @Test
  void exceptionHelpersExposeRootCauseAndStackTrace() {
    IllegalArgumentException cause = new IllegalArgumentException("inner");
    RuntimeException wrapper = new RuntimeException("outer", cause);

    assertThat(Exceptions.rootCause(wrapper)).isSameAs(cause);
    assertThat(Exceptions.stackTrace(wrapper)).contains("outer").contains("inner");
  }
}
