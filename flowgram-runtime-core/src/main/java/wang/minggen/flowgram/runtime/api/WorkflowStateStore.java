package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import wang.minggen.flowgram.runtime.store.MemoryRuntimeStore;
import wang.minggen.flowgram.runtime.store.RuntimeStore;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工作流运行时 API 的数据访问组件。
 */
public class WorkflowStateStore {
  static final String PREFIX = "flowgram:";

  private final RuntimeStore store;

  WorkflowStateStore(RuntimeStore store) {
    this.store = store == null ? new MemoryRuntimeStore() : store;
  }

  RuntimeStore runtimeStore() {
    return store;
  }

  void createTask(FlowgramTaskRecord task, Duration ttl) {
    if (task == null || task.getTaskID() == null) {
      return;
    }
    put(taskKey(task.getTaskID()), task.copy(), ttl);
  }

  FlowgramTaskRecord task(String taskID) {
    Object value = store.get(taskKey(taskID));
    return value instanceof FlowgramTaskRecord ? ((FlowgramTaskRecord) value).copy() : null;
  }

  void updateTaskStatus(String taskID, FlowgramTaskStatus status, Map<String, Object> outputs,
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
    put(taskKey(taskID), task, ttl);
  }

  public void appendLog(String taskID, ExecutionLog log) {
    if (log != null) {
      store.append(logsKey(taskID), log);
    }
  }

  List<ExecutionLog> logs(String taskID, long sinceSequence) {
    List<Object> values = store.range(logsKey(taskID), 0L, -1L);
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

  public void appendEvent(String taskID, ExecutionEvent event) {
    if (event != null) {
      store.append(eventsKey(taskID), event);
    }
  }

  List<ExecutionEvent> events(String taskID, long sinceSequence) {
    List<Object> values = store.range(eventsKey(taskID), 0L, -1L);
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

  public void updateCanvasState(CanvasState canvasState) {
    if (canvasState != null && canvasState.getTaskID() != null) {
      store.put(canvasKey(canvasState.getTaskID()), canvasState);
    }
  }

  CanvasState canvasState(String taskID, long sinceVersion) {
    Object value = store.get(canvasKey(taskID));
    if (!(value instanceof CanvasState)) {
      return null;
    }
    CanvasState canvasState = (CanvasState) value;
    return canvasState.getVersion() > sinceVersion ? canvasState : null;
  }

  void requestCancellation(String taskID) {
    if (taskID != null) {
      store.put(cancelKey(taskID), Boolean.TRUE);
    }
  }

  boolean cancellationRequested(String taskID) {
    return Boolean.TRUE.equals(store.get(cancelKey(taskID)));
  }

  boolean acquireLease(String leaseKey, String owner, long ttlMs) {
    if (leaseKey == null || owner == null) {
      return false;
    }
    String key = leaseKey(leaseKey);
    Object existing = store.get(key);
    Duration ttl = Duration.ofMillis(Math.max(1L, ttlMs));
    if (owner.equals(existing)) {
      store.put(key, owner, ttl);
      return true;
    }
    return store.setIfAbsent(key, owner, ttl);
  }

  boolean releaseLease(String leaseKey, String owner) {
    if (leaseKey == null || owner == null) {
      return false;
    }
    return store.compareAndDelete(leaseKey(leaseKey), owner);
  }

  void clear() {
    store.clearPrefix(PREFIX);
  }

  private void put(String key, Object value, Duration ttl) {
    if (ttl == null) {
      store.put(key, value);
    } else {
      store.put(key, value, ttl);
    }
  }

  private boolean terminal(FlowgramTaskStatus status) {
    return FlowgramTaskStatus.SUCCEEDED.equals(status)
        || FlowgramTaskStatus.FAILED.equals(status)
        || FlowgramTaskStatus.CANCELED.equals(status);
  }

  private String taskKey(String taskID) {
    return PREFIX + "task:" + taskID;
  }

  private String logsKey(String taskID) {
    return PREFIX + "trace:" + taskID + ":logs";
  }

  private String eventsKey(String taskID) {
    return PREFIX + "trace:" + taskID + ":events";
  }

  private String canvasKey(String taskID) {
    return PREFIX + "trace:" + taskID + ":canvas";
  }

  private String cancelKey(String taskID) {
    return PREFIX + "cancel:" + taskID;
  }

  private String leaseKey(String leaseKey) {
    return PREFIX + "lease:" + leaseKey;
  }
}
