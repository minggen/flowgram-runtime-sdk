package wang.minggen.flowgram.runtime.store;

public class StoreEntry<V> {
  private final V value;
  private final long createdAt;
  private volatile long updatedAt;
  private volatile long lastAccessAt;
  private volatile long expireAt;

  StoreEntry(V value, long now, long expireAt) {
    this.value = value;
    this.createdAt = now;
    this.updatedAt = now;
    this.lastAccessAt = now;
    this.expireAt = expireAt;
  }

  public V getValue() {
    return value;
  }

  public long getCreatedAt() {
    return createdAt;
  }

  public long getUpdatedAt() {
    return updatedAt;
  }

  public long getLastAccessAt() {
    return lastAccessAt;
  }

  public long getExpireAt() {
    return expireAt;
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
