package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.observability.ExecutionTrace;
import lombok.Getter;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

@Getter
class WorkflowTask {
  private final String id;
  private final CompletableFuture<Map<String, Object>> processing;
  private final ExecutionTrace trace;
  private final Map<String, Object> inputs;
  private final AtomicReference<Map<String, Object>> finalReport =
      new AtomicReference<Map<String, Object>>();

  WorkflowTask(String id, CompletableFuture<Map<String, Object>> processing, ExecutionTrace trace,
               Map<String, Object> inputs) {
    this.id = id;
    this.processing = processing;
    this.trace = trace;
    this.inputs = inputs;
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
}
