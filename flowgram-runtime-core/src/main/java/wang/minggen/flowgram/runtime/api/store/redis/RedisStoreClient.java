package wang.minggen.flowgram.runtime.api.store.redis;

import java.time.Duration;
import java.util.List;

public interface RedisStoreClient {
  Object get(String key);

  void set(String key, Object value);

  void set(String key, Object value, Duration ttl);

  boolean setIfAbsent(String key, Object value, Duration ttl);

  boolean delete(String key);

  long incr(String key);

  void expire(String key, Duration ttl);

  void rpush(String key, Object value);

  List<Object> lrange(String key, long start, long stop);

  void clearPrefix(String prefix);
}
