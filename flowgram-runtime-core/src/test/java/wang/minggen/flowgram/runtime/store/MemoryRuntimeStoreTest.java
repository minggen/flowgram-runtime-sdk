package wang.minggen.flowgram.runtime.store;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class MemoryRuntimeStoreTest {

  @Test
  void storesValuesWithTtlAndCompareOperations() throws Exception {
    MemoryRuntimeStore store = new MemoryRuntimeStore();

    store.put("value:1", "a");
    assertThat(store.get("value:1")).isEqualTo("a");

    assertThat(store.setIfAbsent("value:1", "b", Duration.ofMillis(100L))).isFalse();
    assertThat(store.get("value:1")).isEqualTo("a");

    assertThat(store.setIfAbsent("value:2", "b", Duration.ofMillis(20L))).isTrue();
    assertThat(store.get("value:2")).isEqualTo("b");
    Thread.sleep(30L);
    assertThat(store.get("value:2")).isNull();

    assertThat(store.compareAndDelete("value:1", "wrong")).isFalse();
    assertThat(store.compareAndDelete("value:1", "a")).isTrue();
    assertThat(store.get("value:1")).isNull();
  }

  @Test
  void appendsAndSlicesLists() {
    MemoryRuntimeStore store = new MemoryRuntimeStore();

    store.append("logs:1", "a");
    store.append("logs:1", "b");
    store.append("logs:1", "c");

    assertThat(store.range("logs:1", 0L, -1L)).containsExactly("a", "b", "c");
    assertThat(store.range("logs:1", 1L, 2L)).containsExactly("b", "c");
    assertThat(store.range("logs:1", 5L, 9L)).isEmpty();
  }

  @Test
  void clearsKeysByPrefixAcrossValuesAndLists() {
    MemoryRuntimeStore store = new MemoryRuntimeStore();
    store.put("flowgram:task:1", "task");
    store.put("other:task:1", "other");
    store.append("flowgram:logs:1", "log");

    store.clearPrefix("flowgram:");

    assertThat(store.get("flowgram:task:1")).isNull();
    assertThat(store.range("flowgram:logs:1", 0L, -1L)).isEmpty();
    assertThat(store.get("other:task:1")).isEqualTo("other");
  }

  @Test
  void returnsDefensiveListCopies() {
    MemoryRuntimeStore store = new MemoryRuntimeStore();
    store.append("items", "a");

    List<Object> values = store.range("items", 0L, -1L);
    values.add("b");

    assertThat(store.range("items", 0L, -1L)).isEqualTo(Arrays.<Object>asList("a"));
  }
}
