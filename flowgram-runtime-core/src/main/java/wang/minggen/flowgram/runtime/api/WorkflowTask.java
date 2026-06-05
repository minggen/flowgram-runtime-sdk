package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.observability.ExecutionTrace;
import lombok.Getter;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Getter
class WorkflowTask {
  private final String id;
  private final CompletableFuture<Map<String, Object>> processing;
  private final ExecutionTrace trace;
  private final Map<String, Object> inputs;

  WorkflowTask(String id, CompletableFuture<Map<String, Object>> processing, ExecutionTrace trace,
               Map<String, Object> inputs) {
    this.id = id;
    this.processing = processing;
    this.trace = trace;
    this.inputs = inputs;
  }
}
