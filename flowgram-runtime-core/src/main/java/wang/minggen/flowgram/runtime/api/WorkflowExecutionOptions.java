package wang.minggen.flowgram.runtime.api;

import lombok.Getter;

/**
 * 工作流运行时 API 的配置项。
 */
@Getter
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
