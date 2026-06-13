package wang.minggen.flowgram.runtime.api;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 工作流运行时 API 的核心类型。
 */
public final class CancellationToken {
  private final AtomicBoolean cancellationRequested = new AtomicBoolean();
  private final WorkflowStateStore stateStore;
  private final String taskID;

  public CancellationToken() {
    this(null, null);
  }

  CancellationToken(WorkflowStateStore stateStore, String taskID) {
    this.stateStore = stateStore;
    this.taskID = taskID;
  }

  public boolean isCancellationRequested() {
    return cancellationRequested.get()
        || (stateStore != null && taskID != null && stateStore.cancellationRequested(taskID));
  }

  boolean requestCancellation() {
    boolean requested = cancellationRequested.compareAndSet(false, true);
    if (stateStore != null && taskID != null) {
      stateStore.requestCancellation(taskID);
      requested = true;
    }
    return requested;
  }
}
