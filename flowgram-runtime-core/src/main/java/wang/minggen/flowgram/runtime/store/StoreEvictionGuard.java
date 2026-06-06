package wang.minggen.flowgram.runtime.store;

public interface StoreEvictionGuard<V> {
  boolean evictable(V value);
}
