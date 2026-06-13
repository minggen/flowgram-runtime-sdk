package wang.minggen.flowgram.runtime.store;

/**
 * 本机 TTL 缓存清理记录前的保护条件。
 */
public interface CacheEvictionGuard<V> {
  boolean evictable(V value);
}
