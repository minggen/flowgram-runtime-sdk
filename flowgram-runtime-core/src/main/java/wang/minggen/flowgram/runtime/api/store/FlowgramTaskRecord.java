package wang.minggen.flowgram.runtime.api.store;

import java.util.LinkedHashMap;
import java.util.Map;

public class FlowgramTaskRecord {
  private String taskID;
  private FlowgramTaskStatus status;
  private Map<String, Object> inputs;
  private Map<String, Object> outputs;
  private String errorMessage;
  private long createdAt;
  private long updatedAt;
  private long completedAt;

  public FlowgramTaskRecord() {
  }

  public FlowgramTaskRecord(String taskID, FlowgramTaskStatus status, Map<String, Object> inputs,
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

  public static FlowgramTaskRecord running(String taskID, Map<String, Object> inputs) {
    long now = System.currentTimeMillis();
    return new FlowgramTaskRecord(taskID, FlowgramTaskStatus.RUNNING, inputs,
        new LinkedHashMap<String, Object>(), null, now, now, 0L);
  }

  public FlowgramTaskRecord copy() {
    return new FlowgramTaskRecord(taskID, status, inputs, outputs, errorMessage, createdAt, updatedAt, completedAt);
  }

  public String getTaskID() {
    return taskID;
  }

  public void setTaskID(String taskID) {
    this.taskID = taskID;
  }

  public FlowgramTaskStatus getStatus() {
    return status;
  }

  public void setStatus(FlowgramTaskStatus status) {
    this.status = status;
  }

  public Map<String, Object> getInputs() {
    return copy(inputs);
  }

  public void setInputs(Map<String, Object> inputs) {
    this.inputs = copy(inputs);
  }

  public Map<String, Object> getOutputs() {
    return copy(outputs);
  }

  public void setOutputs(Map<String, Object> outputs) {
    this.outputs = copy(outputs);
  }

  public String getErrorMessage() {
    return errorMessage;
  }

  public void setErrorMessage(String errorMessage) {
    this.errorMessage = errorMessage;
  }

  public long getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(long createdAt) {
    this.createdAt = createdAt;
  }

  public long getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(long updatedAt) {
    this.updatedAt = updatedAt;
  }

  public long getCompletedAt() {
    return completedAt;
  }

  public void setCompletedAt(long completedAt) {
    this.completedAt = completedAt;
  }

  private static Map<String, Object> copy(Map<String, Object> source) {
    return source == null ? new LinkedHashMap<String, Object>() : new LinkedHashMap<String, Object>(source);
  }
}
