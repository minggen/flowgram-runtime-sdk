package wang.minggen.flowgram.runtime.api;

import java.util.concurrent.atomic.AtomicBoolean;

public final class CancellationToken {
  private final AtomicBoolean cancellationRequested = new AtomicBoolean();
  private final WorkflowStateStore store;
  private final String taskID;

  public CancellationToken() {
    this(null, null);
  }

  CancellationToken(WorkflowStateStore store, String taskID) {
    this.store = store;
    this.taskID = taskID;
  }

  public boolean isCancellationRequested() {
    return cancellationRequested.get()
        || (store != null && taskID != null && store.cancellationRequested(taskID));
  }

  boolean requestCancellation() {
    boolean requested = cancellationRequested.compareAndSet(false, true);
    if (store != null && taskID != null) {
      store.requestCancellation(taskID);
      requested = true;
    }
    return requested;
  }
}
