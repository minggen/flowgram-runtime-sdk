package wang.minggen.flowgram.runtime.api;

import java.util.concurrent.atomic.AtomicBoolean;

public final class CancellationToken {
  private final AtomicBoolean cancellationRequested = new AtomicBoolean();

  public boolean isCancellationRequested() {
    return cancellationRequested.get();
  }

  boolean requestCancellation() {
    return cancellationRequested.compareAndSet(false, true);
  }
}
