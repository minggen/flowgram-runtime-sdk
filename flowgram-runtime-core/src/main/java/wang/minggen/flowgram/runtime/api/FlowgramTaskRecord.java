package wang.minggen.flowgram.runtime.api;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 工作流运行时 API 的核心类型。
 */
class FlowgramTaskRecord {
  private String taskID;
  private FlowgramTaskStatus status;
  private Map<String, Object> inputs;
  private Map<String, Object> outputs;
  private String errorMessage;
  private long createdAt;
  private long updatedAt;
  private long completedAt;

  FlowgramTaskRecord(String taskID, FlowgramTaskStatus status, Map<String, Object> inputs,
                     Map<String, Object> outputs, String errorMessage, long createdAt,
                     long updatedAt, long completedAt) {
    this.taskID = taskID;
    this.status = status;
    this.inputs = copy(inputs);
    this.outputs = copy(outputs);
    this.errorMessage = errorMessage;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.completedAt = completedAt;
  }

  static FlowgramTaskRecord running(String taskID, Map<String, Object> inputs) {
    long now = System.currentTimeMillis();
    return new FlowgramTaskRecord(taskID, FlowgramTaskStatus.RUNNING, inputs,
        new LinkedHashMap<String, Object>(), null, now, now, 0L);
  }

  FlowgramTaskRecord copy() {
    return new FlowgramTaskRecord(taskID, status, inputs, outputs, errorMessage, createdAt, updatedAt, completedAt);
  }

  String getTaskID() {
    return taskID;
  }

  FlowgramTaskStatus getStatus() {
    return status;
  }

  void setStatus(FlowgramTaskStatus status) {
    this.status = status;
  }

  Map<String, Object> getInputs() {
    return copy(inputs);
  }

  Map<String, Object> getOutputs() {
    return copy(outputs);
  }

  void setOutputs(Map<String, Object> outputs) {
    this.outputs = copy(outputs);
  }

  String getErrorMessage() {
    return errorMessage;
  }

  void setErrorMessage(String errorMessage) {
    this.errorMessage = errorMessage;
  }

  long getCreatedAt() {
    return createdAt;
  }

  long getUpdatedAt() {
    return updatedAt;
  }

  void setUpdatedAt(long updatedAt) {
    this.updatedAt = updatedAt;
  }

  long getCompletedAt() {
    return completedAt;
  }

  void setCompletedAt(long completedAt) {
    this.completedAt = completedAt;
  }

  @Override
  public String toString() {
    return "FlowgramTaskRecord{"
        + "taskID='" + taskID + '\''
        + ", status=" + status
        + ", createdAt=" + createdAt
        + ", updatedAt=" + updatedAt
        + ", completedAt=" + completedAt
        + '}';
  }

  private static Map<String, Object> copy(Map<String, Object> source) {
    return source == null ? new LinkedHashMap<String, Object>() : new LinkedHashMap<String, Object>(source);
  }
}
