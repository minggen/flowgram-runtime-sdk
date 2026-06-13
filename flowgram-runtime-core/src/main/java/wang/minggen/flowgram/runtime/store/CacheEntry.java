package wang.minggen.flowgram.runtime.store;

import lombok.Getter;

/**
 * 本机 TTL 缓存中的单条记录。
 */
@Getter
public class CacheEntry<V> {
  private final V value;
  private final long createdAt;
  private volatile long updatedAt;
  private volatile long lastAccessAt;
  private volatile long expireAt;

  CacheEntry(V value, long now, long expireAt) {
    this.value = value;
    this.createdAt = now;
    this.updatedAt = now;
    this.lastAccessAt = now;
    this.expireAt = expireAt;
  }

  void access(long now, boolean refreshTtlOnAccess, long ttlMs) {
    lastAccessAt = now;
    if (refreshTtlOnAccess && ttlMs > 0L) {
      expireAt = now + ttlMs;
      updatedAt = now;
    }
  }

  boolean expired(long now) {
    return expireAt > 0L && now >= expireAt;
  }
}
