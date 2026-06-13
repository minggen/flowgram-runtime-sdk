package wang.minggen.flowgram.runtime.store;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class TtlMemoryCacheTest {

  @Test
  void removesExpiredEntriesOnAccess() throws Exception {
    TtlMemoryCache<String, String> store = new TtlMemoryCache<String, String>(
        CacheOptions.builder().defaultTtl(Duration.ofMillis(10)).maxSize(10).build());

    store.put("task-1", "done");
    Thread.sleep(30L);

    assertThat(store.get("task-1")).isNull();
    assertThat(store.size()).isZero();
  }

  @Test
  void explicitTtlOverridesDefaultTtl() throws Exception {
    TtlMemoryCache<String, String> store = new TtlMemoryCache<String, String>(
        CacheOptions.builder().defaultTtl(Duration.ofHours(1)).maxSize(10).build());

    store.put("task-1", "done", Duration.ofMillis(10));
    Thread.sleep(30L);

    assertThat(store.get("task-1")).isNull();
  }

  @Test
  void evictsLeastRecentlyAccessedEntriesWhenMaxSizeExceeded() {
    TtlMemoryCache<String, String> store = new TtlMemoryCache<String, String>(
        CacheOptions.builder().defaultTtl(Duration.ofHours(1)).maxSize(2).build());

    store.put("task-1", "first");
    store.put("task-2", "second");
    assertThat(store.get("task-1")).isEqualTo("first");
    store.put("task-3", "third");

    assertThat(store.get("task-1")).isEqualTo("first");
    assertThat(store.get("task-2")).isNull();
    assertThat(store.get("task-3")).isEqualTo("third");
  }
}
