package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.observability.ExecutionTrace;
import lombok.Getter;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 工作流运行时 API 的核心类型。
 */
@Getter
class WorkflowTask {
  private final String id;
  private final CompletableFuture<Map<String, Object>> processing;
  private final ExecutionTrace trace;
  private final Map<String, Object> inputs;
  private final CancellationToken cancellationToken;
  private final long createdAt = System.currentTimeMillis();
  private final AtomicLong completedAt = new AtomicLong();
  private final AtomicLong lastAccessAt = new AtomicLong(createdAt);
  private final AtomicReference<Throwable> error = new AtomicReference<Throwable>();
  private final AtomicReference<Map<String, Object>> finalReport =
      new AtomicReference<Map<String, Object>>();

  WorkflowTask(String id, CompletableFuture<Map<String, Object>> processing, ExecutionTrace trace,
               Map<String, Object> inputs, CancellationToken cancellationToken) {
    this.id = id;
    this.processing = processing;
    this.trace = trace;
    this.inputs = inputs;
    this.cancellationToken = cancellationToken == null ? new CancellationToken() : cancellationToken;
    this.processing.whenComplete(new java.util.function.BiConsumer<Map<String, Object>, Throwable>() {
      @Override
      public void accept(Map<String, Object> result, Throwable throwable) {
        completedAt.compareAndSet(0L, System.currentTimeMillis());
        if (throwable != null) {
          error.compareAndSet(null, throwable.getCause() == null ? throwable : throwable.getCause());
        }
      }
    });
  }

  Map<String, Object> finalReport() {
    return finalReport.get();
  }

  Map<String, Object> finalReport(Map<String, Object> report) {
    if (report != null) {
      finalReport.compareAndSet(null, report);
    }
    return finalReport.get();
  }

  void access() {
    lastAccessAt.set(System.currentTimeMillis());
  }

  boolean terminated() {
    return processing.isDone() || processing.isCancelled();
  }

  boolean cancelled() {
    return processing.isCancelled();
  }

  boolean failed() {
    return error.get() != null;
  }

  boolean runningTimedOut(Duration timeout) {
    long timeoutMs = timeout == null ? 0L : timeout.toMillis();
    return !terminated() && timeoutMs > 0L && System.currentTimeMillis() - createdAt >= timeoutMs;
  }

  long getCompletedAt() {
    return completedAt.get();
  }

  long getLastAccessAt() {
    return lastAccessAt.get();
  }
}
