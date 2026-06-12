package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.core.ReportFields;
import wang.minggen.flowgram.runtime.api.store.FlowgramStore;
import wang.minggen.flowgram.runtime.api.store.FlowgramTaskRecord;
import wang.minggen.flowgram.runtime.api.store.FlowgramTaskStatus;
import wang.minggen.flowgram.runtime.api.store.MemoryFlowgramStore;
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
  private final FlowgramStore store;

  WorkflowTaskManager() {
    this(TaskRetentionOptions.defaults(), new MemoryFlowgramStore());
  }

  WorkflowTaskManager(TaskRetentionOptions retentionOptions) {
    this(retentionOptions, new MemoryFlowgramStore());
  }

  WorkflowTaskManager(TaskRetentionOptions retentionOptions, FlowgramStore store) {
    this.retentionOptions = retentionOptions == null ? TaskRetentionOptions.defaults() : retentionOptions;
    this.tasks = new InMemoryWorkflowTaskStore(this.retentionOptions);
    this.store = store == null ? new MemoryFlowgramStore() : store;
  }

  void put(String taskID, CompletableFuture<Map<String, Object>> processing, ExecutionTrace trace,
           Map<String, Object> inputs, CancellationToken cancellationToken) {
    final WorkflowTask task = new WorkflowTask(taskID, processing, trace, inputs, cancellationToken);
    tasks.put(task, retentionOptions.getRunningTimeout());
    store.createTask(FlowgramTaskRecord.running(taskID, inputs), retentionOptions.getRunningTimeout());
    processing.whenComplete(new java.util.function.BiConsumer<Map<String, Object>, Throwable>() {
      @Override
      public void accept(Map<String, Object> result, Throwable throwable) {
        tasks.put(task, retentionOptions.ttlFor(task));
        persistCompletion(task, result, throwable);
      }
    });
  }

  Map<String, Object> awaitResult(String taskID, long timeoutMs) throws Exception {
    WorkflowTask task = tasks.get(taskID);
    if (task == null) {
      return null;
    }
    try {
      Map<String, Object> result = task.getProcessing().get(timeoutMs, TimeUnit.MILLISECONDS);
      persistCompletion(task, result, null);
      return result;
    } catch (java.util.concurrent.CancellationException exception) {
      persistCompletion(task, null, exception);
      throw exception;
    } catch (java.util.concurrent.ExecutionException exception) {
      persistCompletion(task, null, exception);
      throw exception;
    }
  }

  Map<String, Object> result(String taskID) throws Exception {
    WorkflowTask task = tasks.get(taskID);
    if (task == null) {
      FlowgramTaskRecord stored = store.task(taskID);
      return stored != null && FlowgramTaskStatus.SUCCEEDED.equals(stored.getStatus())
          ? stored.getOutputs()
          : null;
    }
    if (!task.getProcessing().isDone()) {
      return null;
    }
    return task.getProcessing().get();
  }

  TaskReport report(String taskID, long sinceVersion, long sinceSequence) {
    WorkflowTask task = tasks.get(taskID);
    Map<String, Object> flowGramReport;
    if (task == null) {
      FlowgramTaskRecord stored = store.task(taskID);
      flowGramReport = stored == null
          ? missingTaskReport(taskID, new IllegalArgumentException("Task not found: " + taskID))
          : storedTaskReport(stored);
    } else {
      flowGramReport = taskReport(taskID, task);
    }
    return new TaskReport(taskID, canvasState(taskID, sinceVersion), logs(taskID, sinceSequence),
        events(taskID, sinceSequence), flowGramReport);
  }

  boolean cancel(String taskID) {
    WorkflowTask task = tasks.get(taskID);
    FlowgramTaskRecord stored = store.task(taskID);
    boolean cancellationRequested = task != null && task.getCancellationToken().requestCancellation();
    boolean cancelled = task != null && task.getProcessing().cancel(true);
    if (taskID != null) {
      store.requestCancellation(taskID);
    }
    if (cancelled && task != null) {
      tasks.put(task, retentionOptions.getCancelledTtl());
    }
    if (cancelled || running(stored)) {
      store.updateTaskStatus(taskID, FlowgramTaskStatus.CANCELED, null, null,
          retentionOptions.getCancelledTtl());
    }
    return cancelled || cancellationRequested || running(stored);
  }

  CanvasState canvasState(String taskID, long sinceVersion) {
    WorkflowTask task = tasks.get(taskID);
    return task == null ? store.canvasState(taskID, sinceVersion) : task.getTrace().canvasState(taskID, sinceVersion);
  }

  List<ExecutionLog> logs(String taskID, long sinceSequence) {
    WorkflowTask task = tasks.get(taskID);
    return task == null ? store.logs(taskID, sinceSequence) : task.getTrace().logs(sinceSequence);
  }

  List<ExecutionEvent> events(String taskID, long sinceSequence) {
    WorkflowTask task = tasks.get(taskID);
    return task == null ? store.events(taskID, sinceSequence) : task.getTrace().events(sinceSequence);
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
    status.put(ReportFields.STATUS, "failed");
    status.put(ReportFields.TERMINATED, true);
    status.put(ReportFields.START_TIME, now);
    status.put(ReportFields.END_TIME, now);
    status.put(ReportFields.TIME_COST, 0L);
    Map<String, Object> message = Maps.emptyLinkedMap();
    message.put(ReportFields.MESSAGE, error == null ? "Task not found: " + taskID : error.getMessage());
    message.put(ReportFields.TIMESTAMP, now);
    Map<String, Object> messages = Maps.emptyLinkedMap();
    messages.put(ReportFields.ERROR, Collections.singletonList(message));
    Map<String, Object> report = Maps.emptyLinkedMap();
    report.put(ReportFields.ID, taskID);
    report.put(ReportFields.TASK_ID, taskID);
    report.put(ReportFields.INPUTS, Collections.emptyMap());
    report.put(ReportFields.OUTPUTS, Collections.emptyMap());
    report.put(ReportFields.WORKFLOW_STATUS, status);
    report.put(ReportFields.REPORTS, Collections.emptyMap());
    report.put(ReportFields.MESSAGES, messages);
    return report;
  }

  private Map<String, Object> storedTaskReport(FlowgramTaskRecord task) {
    long now = System.currentTimeMillis();
    Map<String, Object> status = Maps.emptyLinkedMap();
    status.put(ReportFields.STATUS, statusText(task.getStatus()));
    status.put(ReportFields.TERMINATED, !FlowgramTaskStatus.RUNNING.equals(task.getStatus()));
    status.put(ReportFields.START_TIME, task.getCreatedAt());
    status.put(ReportFields.END_TIME, task.getCompletedAt());
    status.put(ReportFields.TIME_COST, Math.max(0L,
        (task.getCompletedAt() > 0L ? task.getCompletedAt() : now) - task.getCreatedAt()));
    Map<String, Object> messages = Maps.emptyLinkedMap();
    messages.put(ReportFields.LOG, Collections.emptyList());
    messages.put(ReportFields.INFO, Collections.emptyList());
    messages.put(ReportFields.DEBUG, Collections.emptyList());
    messages.put(ReportFields.WARNING, Collections.emptyList());
    messages.put(ReportFields.ERROR, errorMessages(task));
    Map<String, Object> report = Maps.emptyLinkedMap();
    report.put(ReportFields.ID, task.getTaskID());
    report.put(ReportFields.TASK_ID, task.getTaskID());
    report.put(ReportFields.INPUTS, task.getInputs());
    report.put(ReportFields.OUTPUTS, task.getOutputs());
    report.put(ReportFields.WORKFLOW_STATUS, status);
    report.put(ReportFields.REPORTS, Collections.emptyMap());
    report.put(ReportFields.MESSAGES, messages);
    return report;
  }

  private List<Map<String, Object>> errorMessages(FlowgramTaskRecord task) {
    if (!FlowgramTaskStatus.FAILED.equals(task.getStatus()) || task.getErrorMessage() == null) {
      return Collections.emptyList();
    }
    Map<String, Object> message = Maps.emptyLinkedMap();
    message.put(ReportFields.MESSAGE, task.getErrorMessage());
    message.put(ReportFields.TIMESTAMP, task.getCompletedAt());
    return Collections.singletonList(message);
  }

  private String statusText(FlowgramTaskStatus status) {
    if (FlowgramTaskStatus.SUCCEEDED.equals(status)) {
      return "succeeded";
    }
    if (FlowgramTaskStatus.FAILED.equals(status)) {
      return "failed";
    }
    if (FlowgramTaskStatus.CANCELED.equals(status)) {
      return "canceled";
    }
    return "processing";
  }

  private void persistCompletion(WorkflowTask task, Map<String, Object> result, Throwable throwable) {
    if (task.getProcessing().isCancelled() || task.getCancellationToken().isCancellationRequested()) {
      store.updateTaskStatus(task.getId(), FlowgramTaskStatus.CANCELED, null, null,
          retentionOptions.getCancelledTtl());
      return;
    }
    if (throwable == null) {
      store.updateTaskStatus(task.getId(), FlowgramTaskStatus.SUCCEEDED, result, null,
          retentionOptions.getSucceededTtl());
      return;
    }
    Throwable cause = throwable.getCause() == null ? throwable : throwable.getCause();
    store.updateTaskStatus(task.getId(), FlowgramTaskStatus.FAILED, null, cause.getMessage(),
        retentionOptions.getFailedTtl());
  }

  private boolean running(FlowgramTaskRecord task) {
    return task != null && FlowgramTaskStatus.RUNNING.equals(task.getStatus());
  }
}
