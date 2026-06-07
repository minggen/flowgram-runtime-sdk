package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.core.RuntimeDefaults;

import java.time.Duration;

public class TaskRetentionOptions {
  private final Duration runningTimeout;
  private final Duration succeededTtl;
  private final Duration failedTtl;
  private final Duration cancelledTtl;
  private final int maxTasks;

  private TaskRetentionOptions(Duration runningTimeout, Duration succeededTtl, Duration failedTtl,
                               Duration cancelledTtl, int maxTasks) {
    this.runningTimeout = runningTimeout;
    this.succeededTtl = succeededTtl;
    this.failedTtl = failedTtl;
    this.cancelledTtl = cancelledTtl;
    this.maxTasks = maxTasks;
  }

  public static Builder builder() {
    return new Builder();
  }

  public static TaskRetentionOptions defaults() {
    return builder().build();
  }

  public Duration getRunningTimeout() {
    return runningTimeout;
  }

  public Duration getSucceededTtl() {
    return succeededTtl;
  }

  public Duration getFailedTtl() {
    return failedTtl;
  }

  public Duration getCancelledTtl() {
    return cancelledTtl;
  }

  public int getMaxTasks() {
    return maxTasks;
  }

  Duration ttlFor(WorkflowTask task) {
    if (task == null) {
      return succeededTtl;
    }
    if (task.cancelled()) {
      return cancelledTtl;
    }
    if (task.failed()) {
      return failedTtl;
    }
    return succeededTtl;
  }

  public static class Builder {
    private Duration runningTimeout = RuntimeDefaults.TASK_RUNNING_TIMEOUT;
    private Duration succeededTtl = RuntimeDefaults.TASK_SUCCEEDED_TTL;
    private Duration failedTtl = RuntimeDefaults.TASK_FAILED_TTL;
    private Duration cancelledTtl = RuntimeDefaults.TASK_CANCELLED_TTL;
    private int maxTasks = RuntimeDefaults.TASK_MAX_SIZE;

    public Builder runningTimeout(Duration runningTimeout) {
      this.runningTimeout = runningTimeout;
      return this;
    }

    public Builder succeededTtl(Duration succeededTtl) {
      this.succeededTtl = succeededTtl;
      return this;
    }

    public Builder failedTtl(Duration failedTtl) {
      this.failedTtl = failedTtl;
      return this;
    }

    public Builder cancelledTtl(Duration cancelledTtl) {
      this.cancelledTtl = cancelledTtl;
      return this;
    }

    public Builder maxTasks(int maxTasks) {
      this.maxTasks = maxTasks;
      return this;
    }

    public TaskRetentionOptions build() {
      return new TaskRetentionOptions(runningTimeout, succeededTtl, failedTtl, cancelledTtl,
          Math.max(1, maxTasks));
    }
  }
}
