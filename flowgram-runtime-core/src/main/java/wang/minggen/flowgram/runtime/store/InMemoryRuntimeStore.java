package wang.minggen.flowgram.runtime.store;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryRuntimeStore<K, V> implements RuntimeStore<K, V> {
  private final ConcurrentHashMap<K, StoreEntry<V>> entries =
      new ConcurrentHashMap<K, StoreEntry<V>>();
  private final StoreOptions options;
  private final StoreEvictionGuard<V> evictionGuard;

  public InMemoryRuntimeStore(StoreOptions options) {
    this(options, null);
  }

  public InMemoryRuntimeStore(StoreOptions options, StoreEvictionGuard<V> evictionGuard) {
    this.options = options == null ? StoreOptions.defaults() : options;
    this.evictionGuard = evictionGuard;
  }

  @Override
  public void put(K key, V value) {
    put(key, value, options.getDefaultTtl());
  }

  @Override
  public void put(K key, V value, Duration ttl) {
    if (key == null || value == null) {
      return;
    }
    long now = System.currentTimeMillis();
    long ttlMs = StoreOptions.toMillis(ttl);
    long expireAt = ttlMs <= 0L ? 0L : now + ttlMs;
    entries.put(key, new StoreEntry<V>(value, now, expireAt));
    cleanup();
  }

  @Override
  public V get(K key) {
    StoreEntry<V> entry = entries.get(key);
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

  @Override
  public V remove(K key) {
    StoreEntry<V> entry = entries.remove(key);
    return entry == null ? null : entry.getValue();
  }

  @Override
  public Collection<V> values() {
    cleanup();
    List<V> values = new ArrayList<V>();
    for (StoreEntry<V> entry : entries.values()) {
      values.add(entry.getValue());
    }
    return values;
  }

  @Override
  public void clear() {
    entries.clear();
  }

  public int size() {
    cleanup();
    return entries.size();
  }

  public void cleanup() {
    long now = System.currentTimeMillis();
    for (Map.Entry<K, StoreEntry<V>> entry : entries.entrySet()) {
      StoreEntry<V> value = entry.getValue();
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
    List<Map.Entry<K, StoreEntry<V>>> candidates =
        new ArrayList<Map.Entry<K, StoreEntry<V>>>(entries.entrySet());
    Collections.sort(candidates, new Comparator<Map.Entry<K, StoreEntry<V>>>() {
      @Override
      public int compare(Map.Entry<K, StoreEntry<V>> left, Map.Entry<K, StoreEntry<V>> right) {
        long diff = left.getValue().getLastAccessAt() - right.getValue().getLastAccessAt();
        return diff == 0L ? 0 : (diff < 0L ? -1 : 1);
      }
    });
    for (Map.Entry<K, StoreEntry<V>> candidate : candidates) {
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
