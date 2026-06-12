package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.api.store.CancellationStore;

import java.util.concurrent.atomic.AtomicBoolean;

public final class CancellationToken {
  private final AtomicBoolean cancellationRequested = new AtomicBoolean();
  private final CancellationStore store;
  private final String taskID;

  public CancellationToken() {
    this(null, null);
  }

  public CancellationToken(CancellationStore store, String taskID) {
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
