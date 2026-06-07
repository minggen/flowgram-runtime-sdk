package wang.minggen.flowgram.runtime.store;

import wang.minggen.flowgram.runtime.core.RuntimeDefaults;

import java.time.Duration;

public class StoreOptions {
  private final Duration defaultTtl;
  private final int maxSize;
  private final boolean refreshTtlOnAccess;

  private StoreOptions(Duration defaultTtl, int maxSize, boolean refreshTtlOnAccess) {
    this.defaultTtl = defaultTtl;
    this.maxSize = maxSize;
    this.refreshTtlOnAccess = refreshTtlOnAccess;
  }

  public static Builder builder() {
    return new Builder();
  }

  public static StoreOptions defaults() {
    return builder().defaultTtl(RuntimeDefaults.STORE_DEFAULT_TTL).maxSize(RuntimeDefaults.STORE_MAX_SIZE).build();
  }

  public Duration getDefaultTtl() {
    return defaultTtl;
  }

  public int getMaxSize() {
    return maxSize;
  }

  public boolean isRefreshTtlOnAccess() {
    return refreshTtlOnAccess;
  }

  long defaultTtlMs() {
    return toMillis(defaultTtl);
  }

  static long toMillis(Duration duration) {
    return duration == null ? 0L : Math.max(0L, duration.toMillis());
  }

  public static class Builder {
    private Duration defaultTtl = RuntimeDefaults.STORE_DEFAULT_TTL;
    private int maxSize = RuntimeDefaults.STORE_MAX_SIZE;
    private boolean refreshTtlOnAccess;

    public Builder defaultTtl(Duration defaultTtl) {
      this.defaultTtl = defaultTtl;
      return this;
    }

    public Builder maxSize(int maxSize) {
      this.maxSize = maxSize;
      return this;
    }

    public Builder refreshTtlOnAccess(boolean refreshTtlOnAccess) {
      this.refreshTtlOnAccess = refreshTtlOnAccess;
      return this;
    }

    public StoreOptions build() {
      return new StoreOptions(defaultTtl, Math.max(0, maxSize), refreshTtlOnAccess);
    }
  }
}
