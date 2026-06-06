package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import wang.minggen.flowgram.runtime.observability.ExecutionTrace;
import wang.minggen.flowgram.runtime.util.Maps;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

class WorkflowTaskManager {
  private final WorkflowTaskStore tasks;
  private final TaskRetentionOptions retentionOptions;

  WorkflowTaskManager() {
    this(TaskRetentionOptions.defaults());
  }

  WorkflowTaskManager(TaskRetentionOptions retentionOptions) {
    this.retentionOptions = retentionOptions == null ? TaskRetentionOptions.defaults() : retentionOptions;
    this.tasks = new InMemoryWorkflowTaskStore(this.retentionOptions);
  }

  void put(String taskID, CompletableFuture<Map<String, Object>> processing, ExecutionTrace trace,
           Map<String, Object> inputs) {
    final WorkflowTask task = new WorkflowTask(taskID, processing, trace, inputs);
    tasks.put(task, retentionOptions.getRunningTimeout());
    processing.whenComplete(new java.util.function.BiConsumer<Map<String, Object>, Throwable>() {
      @Override
      public void accept(Map<String, Object> result, Throwable throwable) {
        tasks.put(task, retentionOptions.ttlFor(task));
      }
    });
  }

  Map<String, Object> awaitResult(String taskID, long timeoutMs) throws Exception {
    WorkflowTask task = tasks.get(taskID);
    if (task == null) {
      return null;
    }
    return task.getProcessing().get(timeoutMs, TimeUnit.MILLISECONDS);
  }

  Map<String, Object> result(String taskID) throws Exception {
    WorkflowTask task = tasks.get(taskID);
    if (task == null || !task.getProcessing().isDone()) {
      return null;
    }
    return task.getProcessing().get();
  }

  TaskReport report(String taskID, long sinceVersion, long sinceSequence) {
    WorkflowTask task = tasks.get(taskID);
    Map<String, Object> flowGramReport = task == null
        ? missingTaskReport(taskID, new IllegalArgumentException("Task not found: " + taskID))
        : taskReport(taskID, task);
    return new TaskReport(taskID, canvasState(taskID, sinceVersion), logs(taskID, sinceSequence),
        events(taskID, sinceSequence), flowGramReport);
  }

  boolean cancel(String taskID) {
    WorkflowTask task = tasks.get(taskID);
    boolean cancelled = task != null && task.getProcessing().cancel(true);
    if (cancelled) {
      tasks.put(task, retentionOptions.getCancelledTtl());
    }
    return cancelled;
  }

  CanvasState canvasState(String taskID, long sinceVersion) {
    WorkflowTask task = tasks.get(taskID);
    return task == null ? null : task.getTrace().canvasState(taskID, sinceVersion);
  }

  List<ExecutionLog> logs(String taskID, long sinceSequence) {
    WorkflowTask task = tasks.get(taskID);
    return task == null ? Collections.<ExecutionLog>emptyList() : task.getTrace().logs(sinceSequence);
  }

  List<ExecutionEvent> events(String taskID, long sinceSequence) {
    WorkflowTask task = tasks.get(taskID);
    return task == null ? Collections.<ExecutionEvent>emptyList() : task.getTrace().events(sinceSequence);
  }

  void clear() {
    tasks.clear();
  }

  private Map<String, Object> taskReport(String taskID, WorkflowTask task) {
    task.access();
    Map<String, Object> cachedFinalReport = task.finalReport();
    if (cachedFinalReport != null) {
      return cachedFinalReport;
    }
    boolean done = task.getProcessing().isDone();
    boolean cancelled = task.getProcessing().isCancelled();
    if (!done && !cancelled) {
      return task.getTrace().report(taskID, task.getInputs(), null, false, false, null);
    }
    Map<String, Object> outputs = null;
    Throwable error = null;
    if (!cancelled) {
      try {
        outputs = task.getProcessing().get();
      } catch (Exception exception) {
        error = exception.getCause() == null ? exception : exception.getCause();
      }
    }
    return task.finalReport(task.getTrace().report(taskID, task.getInputs(), outputs, done, cancelled, error));
  }

  private Map<String, Object> missingTaskReport(String taskID, Throwable error) {
    long now = System.currentTimeMillis();
    Map<String, Object> status = Maps.emptyLinkedMap();
    status.put("status", "failed");
    status.put("terminated", true);
    status.put("startTime", now);
    status.put("endTime", now);
    status.put("timeCost", 0L);
    Map<String, Object> message = Maps.emptyLinkedMap();
    message.put("message", error == null ? "Task not found: " + taskID : error.getMessage());
    message.put("timestamp", now);
    Map<String, Object> messages = Maps.emptyLinkedMap();
    messages.put("error", Collections.singletonList(message));
    Map<String, Object> report = Maps.emptyLinkedMap();
    report.put("id", taskID);
    report.put("taskID", taskID);
    report.put("inputs", Collections.emptyMap());
    report.put("outputs", Collections.emptyMap());
    report.put("workflowStatus", status);
    report.put("reports", Collections.emptyMap());
    report.put("messages", messages);
    return report;
  }
}
