package wang.minggen.flowgram.runtime.store;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 带 TTL 和容量上限的本机内存缓存工具，不作为 RuntimeStore 扩展点。
 */
public class TtlMemoryCache<K, V> {
  private final ConcurrentHashMap<K, CacheEntry<V>> entries =
      new ConcurrentHashMap<K, CacheEntry<V>>();
  private final CacheOptions options;
  private final CacheEvictionGuard<V> evictionGuard;

  public TtlMemoryCache(CacheOptions options) {
    this(options, null);
  }

  public TtlMemoryCache(CacheOptions options, CacheEvictionGuard<V> evictionGuard) {
    this.options = options == null ? CacheOptions.defaults() : options;
    this.evictionGuard = evictionGuard;
  }

  public void put(K key, V value) {
    put(key, value, options.getDefaultTtl());
  }

  public void put(K key, V value, Duration ttl) {
    if (key == null || value == null) {
      return;
    }
    long now = System.currentTimeMillis();
    long ttlMs = CacheOptions.toMillis(ttl);
    long expireAt = ttlMs <= 0L ? 0L : now + ttlMs;
    entries.put(key, new CacheEntry<V>(value, now, expireAt));
    cleanup();
  }

  public V get(K key) {
    CacheEntry<V> entry = entries.get(key);
    if (entry == null) {
      return null;
    }
    long now = System.currentTimeMillis();
    if (entry.expired(now) && evictable(entry.getValue())) {
      entries.remove(key, entry);
      return null;
    }
    entry.access(now, options.isRefreshTtlOnAccess(), options.defaultTtlMs());
    return entry.getValue();
  }

  public V remove(K key) {
    CacheEntry<V> entry = entries.remove(key);
    return entry == null ? null : entry.getValue();
  }

  public Collection<V> values() {
    cleanup();
    List<V> values = new ArrayList<V>();
    for (CacheEntry<V> entry : entries.values()) {
      values.add(entry.getValue());
    }
    return values;
  }

  public void clear() {
    entries.clear();
  }

  public int size() {
    cleanup();
    return entries.size();
  }

  public void cleanup() {
    long now = System.currentTimeMillis();
    for (Map.Entry<K, CacheEntry<V>> entry : entries.entrySet()) {
      CacheEntry<V> value = entry.getValue();
      if (value.expired(now) && evictable(value.getValue())) {
        entries.remove(entry.getKey(), value);
      }
    }
    evictOverflow();
  }

  private void evictOverflow() {
    int maxSize = options.getMaxSize();
    if (maxSize <= 0 || entries.size() <= maxSize) {
      return;
    }
    List<Map.Entry<K, CacheEntry<V>>> candidates =
        new ArrayList<Map.Entry<K, CacheEntry<V>>>(entries.entrySet());
    Collections.sort(candidates, new Comparator<Map.Entry<K, CacheEntry<V>>>() {
      @Override
      public int compare(Map.Entry<K, CacheEntry<V>> left, Map.Entry<K, CacheEntry<V>> right) {
        long diff = left.getValue().getLastAccessAt() - right.getValue().getLastAccessAt();
        return diff == 0L ? 0 : (diff < 0L ? -1 : 1);
      }
    });
    for (Map.Entry<K, CacheEntry<V>> candidate : candidates) {
      if (entries.size() <= maxSize) {
        return;
      }
      if (evictable(candidate.getValue().getValue())) {
        entries.remove(candidate.getKey(), candidate.getValue());
      }
    }
  }

  private boolean evictable(V value) {
    return evictionGuard == null || evictionGuard.evictable(value);
  }
}
