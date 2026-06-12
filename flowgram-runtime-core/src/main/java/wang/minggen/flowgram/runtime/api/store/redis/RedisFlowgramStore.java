package wang.minggen.flowgram.runtime.api.store.redis;

import wang.minggen.flowgram.runtime.api.store.FlowgramStore;
import wang.minggen.flowgram.runtime.api.store.FlowgramTaskRecord;
import wang.minggen.flowgram.runtime.api.store.FlowgramTaskStatus;
import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RedisFlowgramStore implements FlowgramStore {
  private final RedisStoreClient client;
  private final String prefix;

  public RedisFlowgramStore(RedisStoreClient client) {
    this(client, "flowgram");
  }

  public RedisFlowgramStore(RedisStoreClient client, String prefix) {
    if (client == null) {
      throw new IllegalArgumentException("client must not be null");
    }
    this.client = client;
    this.prefix = normalizePrefix(prefix);
  }

  @Override
  public void createTask(FlowgramTaskRecord task) {
    createTask(task, null);
  }

  @Override
  public void createTask(FlowgramTaskRecord task, Duration ttl) {
    if (task == null || task.getTaskID() == null) {
      return;
    }
    set(taskKey(task.getTaskID()), task.copy(), ttl);
  }

  @Override
  public FlowgramTaskRecord task(String taskID) {
    Object value = client.get(taskKey(taskID));
    return value instanceof FlowgramTaskRecord ? ((FlowgramTaskRecord) value).copy() : null;
  }

  @Override
  public void updateTaskStatus(String taskID, FlowgramTaskStatus status, Map<String, Object> outputs,
                               String errorMessage) {
    updateTaskStatus(taskID, status, outputs, errorMessage, null);
  }

  @Override
  public void updateTaskStatus(String taskID, FlowgramTaskStatus status, Map<String, Object> outputs,
                               String errorMessage, Duration ttl) {
    FlowgramTaskRecord task = task(taskID);
    if (task == null) {
      task = FlowgramTaskRecord.running(taskID, new LinkedHashMap<String, Object>());
    }
    long now = System.currentTimeMillis();
    task.setStatus(status);
    task.setOutputs(outputs);
    task.setErrorMessage(errorMessage);
    task.setUpdatedAt(now);
    if (terminal(status)) {
      task.setCompletedAt(now);
    }
    set(taskKey(taskID), task, ttl);
  }

  @Override
  public void appendLog(String taskID, ExecutionLog log) {
    if (log != null) {
      client.rpush(logsKey(taskID), log);
    }
  }

  @Override
  public List<ExecutionLog> logs(String taskID, long sinceSequence) {
    List<Object> values = client.lrange(logsKey(taskID), 0L, -1L);
    if (values.isEmpty()) {
      return Collections.emptyList();
    }
    List<ExecutionLog> result = new ArrayList<ExecutionLog>();
    for (Object value : values) {
      if (value instanceof ExecutionLog && ((ExecutionLog) value).getSequence() > sinceSequence) {
        result.add((ExecutionLog) value);
      }
    }
    return result;
  }

  @Override
  public void appendEvent(String taskID, ExecutionEvent event) {
    if (event != null) {
      client.rpush(eventsKey(taskID), event);
    }
  }

  @Override
  public List<ExecutionEvent> events(String taskID, long sinceSequence) {
    List<Object> values = client.lrange(eventsKey(taskID), 0L, -1L);
    if (values.isEmpty()) {
      return Collections.emptyList();
    }
    List<ExecutionEvent> result = new ArrayList<ExecutionEvent>();
    for (Object value : values) {
      if (value instanceof ExecutionEvent && ((ExecutionEvent) value).getSequence() > sinceSequence) {
        result.add((ExecutionEvent) value);
      }
    }
    return result;
  }

  @Override
  public void updateCanvasState(CanvasState canvasState) {
    if (canvasState != null && canvasState.getTaskID() != null) {
      client.set(canvasKey(canvasState.getTaskID()), canvasState);
    }
  }

  @Override
  public CanvasState canvasState(String taskID, long sinceVersion) {
    Object value = client.get(canvasKey(taskID));
    if (!(value instanceof CanvasState)) {
      return null;
    }
    CanvasState canvasState = (CanvasState) value;
    return canvasState.getVersion() > sinceVersion ? canvasState : null;
  }

  @Override
  public void requestCancellation(String taskID) {
    if (taskID != null) {
      client.set(cancelKey(taskID), Boolean.TRUE);
    }
  }

  @Override
  public boolean cancellationRequested(String taskID) {
    return Boolean.TRUE.equals(client.get(cancelKey(taskID)));
  }

  @Override
  public boolean acquireLease(String leaseKey, String owner, long ttlMs) {
    if (leaseKey == null || owner == null) {
      return false;
    }
    String key = leaseKey(leaseKey);
    Object existing = client.get(key);
    if (owner.equals(existing)) {
      client.set(key, owner, Duration.ofMillis(Math.max(1L, ttlMs)));
      return true;
    }
    return client.setIfAbsent(key, owner, Duration.ofMillis(Math.max(1L, ttlMs)));
  }

  @Override
  public boolean releaseLease(String leaseKey, String owner) {
    String key = leaseKey(leaseKey);
    Object existing = client.get(key);
    if (owner == null || !owner.equals(existing)) {
      return false;
    }
    return client.delete(key);
  }

  @Override
  public void clear() {
    client.clearPrefix(prefix + ":");
  }

  private void set(String key, Object value, Duration ttl) {
    if (ttl == null) {
      client.set(key, value);
    } else {
      client.set(key, value, ttl);
    }
  }

  private boolean terminal(FlowgramTaskStatus status) {
    return FlowgramTaskStatus.SUCCEEDED.equals(status)
        || FlowgramTaskStatus.FAILED.equals(status)
        || FlowgramTaskStatus.CANCELED.equals(status);
  }

  private String normalizePrefix(String prefix) {
    return prefix == null || prefix.length() == 0 ? "flowgram" : prefix;
  }

  private String taskKey(String taskID) {
    return prefix + ":task:" + taskID;
  }

  private String logsKey(String taskID) {
    return prefix + ":trace:" + taskID + ":logs";
  }

  private String eventsKey(String taskID) {
    return prefix + ":trace:" + taskID + ":events";
  }

  private String canvasKey(String taskID) {
    return prefix + ":trace:" + taskID + ":canvas";
  }

  private String cancelKey(String taskID) {
    return prefix + ":cancel:" + taskID;
  }

  private String leaseKey(String leaseKey) {
    return prefix + ":lease:" + leaseKey;
  }
}
