package wang.minggen.flowgram.runtime.api.store.redis;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryRedisStoreClient implements RedisStoreClient {
  private final Map<String, Entry> entries = new ConcurrentHashMap<String, Entry>();

  @Override
  public Object get(String key) {
    Entry entry = liveEntry(key);
    return entry == null ? null : entry.getValue();
  }

  @Override
  public void set(String key, Object value) {
    entries.put(key, new Entry(value, 0L));
  }

  @Override
  public void set(String key, Object value, Duration ttl) {
    entries.put(key, new Entry(value, expiresAt(ttl)));
  }

  @Override
  public boolean setIfAbsent(String key, Object value, Duration ttl) {
    synchronized (entries) {
      if (liveEntry(key) != null) {
        return false;
      }
      entries.put(key, new Entry(value, expiresAt(ttl)));
      return true;
    }
  }

  @Override
  public boolean delete(String key) {
    return entries.remove(key) != null;
  }

  @Override
  public long incr(String key) {
    synchronized (entries) {
      Object current = get(key);
      long next = current instanceof Number ? ((Number) current).longValue() + 1L : 1L;
      set(key, Long.valueOf(next));
      return next;
    }
  }

  @Override
  public void expire(String key, Duration ttl) {
    synchronized (entries) {
      Entry entry = liveEntry(key);
      if (entry != null) {
        entries.put(key, new Entry(entry.getValue(), expiresAt(ttl)));
      }
    }
  }

  @Override
  public void rpush(String key, Object value) {
    synchronized (entries) {
      Entry entry = liveEntry(key);
      List<Object> list;
      if (entry != null && entry.getValue() instanceof List) {
        list = new ArrayList<Object>((List<?>) entry.getValue());
      } else {
        list = new ArrayList<Object>();
      }
      list.add(value);
      entries.put(key, new Entry(list, entry == null ? 0L : entry.getExpiresAt()));
    }
  }

  @Override
  public List<Object> lrange(String key, long start, long stop) {
    Entry entry = liveEntry(key);
    if (entry == null || !(entry.getValue() instanceof List)) {
      return Collections.emptyList();
    }
    List<?> source = (List<?>) entry.getValue();
    int size = source.size();
    int from = normalizeIndex(start, size);
    int to = stop < 0 ? size - 1 : normalizeIndex(stop, size);
    if (size == 0 || from > to || from >= size) {
      return Collections.emptyList();
    }
    List<Object> result = new ArrayList<Object>();
    for (int index = Math.max(0, from); index <= Math.min(size - 1, to); index++) {
      result.add(source.get(index));
    }
    return result;
  }

  @Override
  public void clearPrefix(String prefix) {
    Iterator<String> iterator = entries.keySet().iterator();
    while (iterator.hasNext()) {
      String key = iterator.next();
      if (prefix == null || key.startsWith(prefix)) {
        iterator.remove();
      }
    }
  }

  private Entry liveEntry(String key) {
    Entry entry = entries.get(key);
    if (entry == null) {
      return null;
    }
    if (entry.expired()) {
      entries.remove(key);
      return null;
    }
    return entry;
  }

  private long expiresAt(Duration ttl) {
    if (ttl == null || ttl.toMillis() <= 0L) {
      return 0L;
    }
    return System.currentTimeMillis() + ttl.toMillis();
  }

  private int normalizeIndex(long index, int size) {
    if (index < 0) {
      return (int) Math.max(0L, size + index);
    }
    return (int) Math.min(Integer.MAX_VALUE, index);
  }

  private static class Entry {
    private final Object value;
    private final long expiresAt;

    Entry(Object value, long expiresAt) {
      this.value = value;
      this.expiresAt = expiresAt;
    }

    Object getValue() {
      return value;
    }

    long getExpiresAt() {
      return expiresAt;
    }

    boolean expired() {
      return expiresAt > 0L && System.currentTimeMillis() >= expiresAt;
    }
  }
}
