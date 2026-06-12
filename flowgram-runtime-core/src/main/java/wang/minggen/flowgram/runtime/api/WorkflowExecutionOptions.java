package wang.minggen.flowgram.runtime.api;

public final class WorkflowExecutionOptions {
  private final long defaultNodeTimeoutMs;

  private WorkflowExecutionOptions(long defaultNodeTimeoutMs) {
    this.defaultNodeTimeoutMs = defaultNodeTimeoutMs;
  }

  public static WorkflowExecutionOptions defaults() {
    return builder().build();
  }

  public static Builder builder() {
    return new Builder();
  }

  public long getDefaultNodeTimeoutMs() {
    return defaultNodeTimeoutMs;
  }

  public static final class Builder {
    private long defaultNodeTimeoutMs;

    public Builder defaultNodeTimeoutMs(long defaultNodeTimeoutMs) {
      this.defaultNodeTimeoutMs = defaultNodeTimeoutMs;
      return this;
    }

    public WorkflowExecutionOptions build() {
      return new WorkflowExecutionOptions(Math.max(0L, defaultNodeTimeoutMs));
    }
  }
}
