package wang.minggen.flowgram.runtime.store;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 运行时存储层的数据访问组件。
 */
public class MemoryRuntimeStore implements RuntimeStore {
  private final ConcurrentHashMap<String, CacheEntry<Object>> values =
      new ConcurrentHashMap<String, CacheEntry<Object>>();
  private final ConcurrentHashMap<String, CacheEntry<List<Object>>> lists =
      new ConcurrentHashMap<String, CacheEntry<List<Object>>>();
  private final CacheOptions options;

  public MemoryRuntimeStore() {
    this(CacheOptions.defaults());
  }

  public MemoryRuntimeStore(CacheOptions options) {
    this.options = options == null ? CacheOptions.defaults() : options;
  }

  @Override
  public void put(String key, Object value) {
    put(key, value, options.getDefaultTtl());
  }

  @Override
  public void put(String key, Object value, Duration ttl) {
    if (key == null || value == null) {
      return;
    }
    values.put(key, entry(value, ttl));
    cleanup();
  }

  @Override
  public Object get(String key) {
    CacheEntry<Object> entry = values.get(key);
    if (entry == null) {
      return null;
    }
    long now = System.currentTimeMillis();
    if (entry.expired(now)) {
      values.remove(key, entry);
      return null;
    }
    entry.access(now, options.isRefreshTtlOnAccess(), options.defaultTtlMs());
    return entry.getValue();
  }

  @Override
  public Object remove(String key) {
    CacheEntry<Object> entry = values.remove(key);
    return entry == null ? null : entry.getValue();
  }

  @Override
  public boolean setIfAbsent(String key, Object value, Duration ttl) {
    if (key == null || value == null) {
      return false;
    }
    cleanupValue(key);
    CacheEntry<Object> previous = values.putIfAbsent(key, entry(value, ttl));
    cleanup();
    return previous == null;
  }

  @Override
  public boolean compareAndDelete(String key, Object expectedValue) {
    CacheEntry<Object> entry = values.get(key);
    if (entry == null || expectedValue == null || !expectedValue.equals(entry.getValue())) {
      return false;
    }
    return values.remove(key, entry);
  }

  @Override
  public void append(String key, Object value) {
    if (key == null || value == null) {
      return;
    }
    cleanupList(key);
    CacheEntry<List<Object>> existing = lists.get(key);
    if (existing == null) {
      List<Object> created = Collections.synchronizedList(new ArrayList<Object>());
      CacheEntry<List<Object>> createdEntry = entry(created, options.getDefaultTtl());
      CacheEntry<List<Object>> previous = lists.putIfAbsent(key, createdEntry);
      existing = previous == null ? createdEntry : previous;
    }
    synchronized (existing.getValue()) {
      existing.getValue().add(value);
    }
    cleanup();
  }

  @Override
  public List<Object> range(String key, long start, long end) {
    CacheEntry<List<Object>> entry = lists.get(key);
    if (entry == null) {
      return Collections.emptyList();
    }
    long now = System.currentTimeMillis();
    if (entry.expired(now)) {
      lists.remove(key, entry);
      return Collections.emptyList();
    }
    entry.access(now, options.isRefreshTtlOnAccess(), options.defaultTtlMs());
    synchronized (entry.getValue()) {
      int size = entry.getValue().size();
      int from = normalizeStart(start, size);
      int to = normalizeEnd(end, size);
      if (from >= size || from > to) {
        return Collections.emptyList();
      }
      return new ArrayList<Object>(entry.getValue().subList(from, to + 1));
    }
  }

  @Override
  public void clearPrefix(String prefix) {
    if (prefix == null) {
      return;
    }
    for (String key : values.keySet()) {
      if (key.startsWith(prefix)) {
        values.remove(key);
      }
    }
    for (String key : lists.keySet()) {
      if (key.startsWith(prefix)) {
        lists.remove(key);
      }
    }
  }

  @Override
  public void clear() {
    values.clear();
    lists.clear();
  }

  private <V> CacheEntry<V> entry(V value, Duration ttl) {
    long now = System.currentTimeMillis();
    long ttlMs = CacheOptions.toMillis(ttl);
    long expireAt = ttlMs <= 0L ? 0L : now + ttlMs;
    return new CacheEntry<V>(value, now, expireAt);
  }

  private void cleanup() {
    long now = System.currentTimeMillis();
    for (Map.Entry<String, CacheEntry<Object>> entry : values.entrySet()) {
      if (entry.getValue().expired(now)) {
        values.remove(entry.getKey(), entry.getValue());
      }
    }
    for (Map.Entry<String, CacheEntry<List<Object>>> entry : lists.entrySet()) {
      if (entry.getValue().expired(now)) {
        lists.remove(entry.getKey(), entry.getValue());
      }
    }
    evictOverflow();
  }

  private void cleanupValue(String key) {
    CacheEntry<Object> entry = values.get(key);
    if (entry != null && entry.expired(System.currentTimeMillis())) {
      values.remove(key, entry);
    }
  }

  private void cleanupList(String key) {
    CacheEntry<List<Object>> entry = lists.get(key);
    if (entry != null && entry.expired(System.currentTimeMillis())) {
      lists.remove(key, entry);
    }
  }

  private void evictOverflow() {
    int maxSize = options.getMaxSize();
    if (maxSize <= 0 || values.size() + lists.size() <= maxSize) {
      return;
    }
    List<Map.Entry<String, CacheEntry<Object>>> valueEntries =
        new ArrayList<Map.Entry<String, CacheEntry<Object>>>(values.entrySet());
    Collections.sort(valueEntries, new Comparator<Map.Entry<String, CacheEntry<Object>>>() {
      @Override
      public int compare(Map.Entry<String, CacheEntry<Object>> left, Map.Entry<String, CacheEntry<Object>> right) {
        long diff = left.getValue().getLastAccessAt() - right.getValue().getLastAccessAt();
        return diff == 0L ? 0 : (diff < 0L ? -1 : 1);
      }
    });
    for (Map.Entry<String, CacheEntry<Object>> candidate : valueEntries) {
      if (values.size() + lists.size() <= maxSize) {
        return;
      }
      values.remove(candidate.getKey(), candidate.getValue());
    }
  }

  private int normalizeStart(long start, int size) {
    if (start < 0L) {
      return Math.max(0, size + (int) start);
    }
    return (int) Math.min(start, Integer.MAX_VALUE);
  }

  private int normalizeEnd(long end, int size) {
    if (size == 0) {
      return -1;
    }
    if (end < 0L) {
      return size - 1;
    }
    return (int) Math.min(end, size - 1L);
  }
}
