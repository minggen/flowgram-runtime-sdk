package wang.minggen.flowgram.runtime.store;

import java.time.Duration;
import java.util.List;

/**
 * 运行时存储层的扩展契约。
 */
public interface RuntimeStore {
  void put(String key, Object value);

  void put(String key, Object value, Duration ttl);

  Object get(String key);

  Object remove(String key);

  boolean setIfAbsent(String key, Object value, Duration ttl);

  boolean compareAndDelete(String key, Object expectedValue);

  void append(String key, Object value);

  List<Object> range(String key, long start, long end);

  void clearPrefix(String prefix);

  void clear();
}
