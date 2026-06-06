package wang.minggen.flowgram.runtime.store;

import java.time.Duration;
import java.util.Collection;

public interface RuntimeStore<K, V> {
  void put(K key, V value);

  void put(K key, V value, Duration ttl);

  V get(K key);

  V remove(K key);

  Collection<V> values();

  void clear();
}
