package com.example.flowgramdemo;

import org.springframework.stereotype.Component;
import wang.minggen.flowgram.runtime.store.MemoryRuntimeStore;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class DemoMemoryRuntimeStore extends MemoryRuntimeStore {
  private final AtomicLong valueWriteCount = new AtomicLong();
  private final AtomicLong listAppendCount = new AtomicLong();

  @Override
  public void put(String key, Object value) {
    valueWriteCount.incrementAndGet();
    super.put(key, value);
  }

  @Override
  public void put(String key, Object value, Duration ttl) {
    valueWriteCount.incrementAndGet();
    super.put(key, value, ttl);
  }

  @Override
  public void append(String key, Object value) {
    listAppendCount.incrementAndGet();
    super.append(key, value);
  }

  public long getValueWriteCount() {
    return valueWriteCount.get();
  }

  public long getListAppendCount() {
    return listAppendCount.get();
  }
}
