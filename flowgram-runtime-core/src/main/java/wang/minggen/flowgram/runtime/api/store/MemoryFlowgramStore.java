package wang.minggen.flowgram.runtime.api.store;

import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import wang.minggen.flowgram.runtime.store.InMemoryRuntimeStore;
import wang.minggen.flowgram.runtime.store.StoreOptions;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MemoryFlowgramStore implements FlowgramStore {
  private final InMemoryRuntimeStore<String, FlowgramTaskRecord> tasks;
  private final InMemoryRuntimeStore<String, TraceRecord> traces;
  private final InMemoryRuntimeStore<String, Boolean> cancellations;
  private final InMemoryRuntimeStore<String, LeaseRecord> leases;

  public MemoryFlowgramStore() {
    this(StoreOptions.defaults());
  }

  public MemoryFlowgramStore(StoreOptions options) {
    StoreOptions resolvedOptions = options == null ? StoreOptions.defaults() : options;
    this.tasks = new InMemoryRuntimeStore<String, FlowgramTaskRecord>(resolvedOptions);
    this.traces = new InMemoryRuntimeStore<String, TraceRecord>(resolvedOptions);
    this.cancellations = new InMemoryRuntimeStore<String, Boolean>(resolvedOptions);
    this.leases = new InMemoryRuntimeStore<String, LeaseRecord>(resolvedOptions);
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
    if (ttl == null) {
      tasks.put(task.getTaskID(), task.copy());
    } else {
      tasks.put(task.getTaskID(), task.copy(), ttl);
    }
    traceRecord(task.getTaskID());
  }

  @Override
  public FlowgramTaskRecord task(String taskID) {
    FlowgramTaskRecord task = tasks.get(taskID);
    return task == null ? null : task.copy();
  }

  @Override
  public void updateTaskStatus(String taskID, FlowgramTaskStatus status, Map<String, Object> outputs,
                               String errorMessage) {
    updateTaskStatus(taskID, status, outputs, errorMessage, null);
  }

  @Override
  public void updateTaskStatus(String taskID, FlowgramTaskStatus status, Map<String, Object> outputs,
                               String errorMessage, Duration ttl) {
    FlowgramTaskRecord task = tasks.get(taskID);
    if (task == null) {
      task = FlowgramTaskRecord.running(taskID, new LinkedHashMap<String, Object>());
    } else {
      task = task.copy();
    }
    long now = System.currentTimeMillis();
    task.setStatus(status);
    task.setOutputs(outputs);
    task.setErrorMessage(errorMessage);
    task.setUpdatedAt(now);
    if (terminal(status)) {
      task.setCompletedAt(now);
    }
    if (ttl == null) {
      tasks.put(taskID, task);
    } else {
      tasks.put(taskID, task, ttl);
    }
  }

  @Override
  public void appendLog(String taskID, ExecutionLog log) {
    if (log == null) {
      return;
    }
    TraceRecord trace = traceRecord(taskID);
    synchronized (trace) {
      trace.logs.add(log);
    }
  }

  @Override
  public List<ExecutionLog> logs(String taskID, long sinceSequence) {
    TraceRecord trace = traces.get(taskID);
    if (trace == null) {
      return Collections.emptyList();
    }
    synchronized (trace) {
      List<ExecutionLog> result = new ArrayList<ExecutionLog>();
      for (ExecutionLog log : trace.logs) {
        if (log.getSequence() > sinceSequence) {
          result.add(log);
        }
      }
      return result;
    }
  }

  @Override
  public void appendEvent(String taskID, ExecutionEvent event) {
    if (event == null) {
      return;
    }
    TraceRecord trace = traceRecord(taskID);
    synchronized (trace) {
      trace.events.add(event);
    }
  }

  @Override
  public List<ExecutionEvent> events(String taskID, long sinceSequence) {
    TraceRecord trace = traces.get(taskID);
    if (trace == null) {
      return Collections.emptyList();
    }
    synchronized (trace) {
      List<ExecutionEvent> result = new ArrayList<ExecutionEvent>();
      for (ExecutionEvent event : trace.events) {
        if (event.getSequence() > sinceSequence) {
          result.add(event);
        }
      }
      return result;
    }
  }

  @Override
  public void updateCanvasState(CanvasState canvasState) {
    if (canvasState == null || canvasState.getTaskID() == null) {
      return;
    }
    TraceRecord trace = traceRecord(canvasState.getTaskID());
    synchronized (trace) {
      trace.canvasState = canvasState;
    }
  }

  @Override
  public CanvasState canvasState(String taskID, long sinceVersion) {
    TraceRecord trace = traces.get(taskID);
    if (trace == null) {
      return null;
    }
    synchronized (trace) {
      CanvasState canvasState = trace.canvasState;
      return canvasState != null && canvasState.getVersion() > sinceVersion ? canvasState : null;
    }
  }

  @Override
  public void requestCancellation(String taskID) {
    if (taskID != null) {
      cancellations.put(taskID, Boolean.TRUE);
    }
  }

  @Override
  public boolean cancellationRequested(String taskID) {
    return Boolean.TRUE.equals(cancellations.get(taskID));
  }

  @Override
  public boolean acquireLease(String leaseKey, String owner, long ttlMs) {
    if (leaseKey == null || owner == null) {
      return false;
    }
    LeaseRecord existing = leases.get(leaseKey);
    if (existing != null && !owner.equals(existing.getOwner())) {
      return false;
    }
    leases.put(leaseKey, new LeaseRecord(owner, System.currentTimeMillis()),
        Duration.ofMillis(Math.max(1L, ttlMs)));
    return true;
  }

  @Override
  public boolean releaseLease(String leaseKey, String owner) {
    LeaseRecord existing = leases.get(leaseKey);
    if (existing == null || owner == null || !owner.equals(existing.getOwner())) {
      return false;
    }
    leases.remove(leaseKey);
    return true;
  }

  @Override
  public void clear() {
    tasks.clear();
    traces.clear();
    cancellations.clear();
    leases.clear();
  }

  private TraceRecord traceRecord(String taskID) {
    TraceRecord trace = traces.get(taskID);
    if (trace != null) {
      return trace;
    }
    TraceRecord created = new TraceRecord();
    traces.put(taskID, created);
    TraceRecord stored = traces.get(taskID);
    return stored == null ? created : stored;
  }

  private boolean terminal(FlowgramTaskStatus status) {
    return FlowgramTaskStatus.SUCCEEDED.equals(status)
        || FlowgramTaskStatus.FAILED.equals(status)
        || FlowgramTaskStatus.CANCELED.equals(status);
  }

  private static class TraceRecord {
    private final List<ExecutionLog> logs = new ArrayList<ExecutionLog>();
    private final List<ExecutionEvent> events = new ArrayList<ExecutionEvent>();
    private CanvasState canvasState;
  }

  private static class LeaseRecord {
    private final String owner;
    private final long acquiredAt;

    LeaseRecord(String owner, long acquiredAt) {
      this.owner = owner;
      this.acquiredAt = acquiredAt;
    }

    String getOwner() {
      return owner;
    }

    long getAcquiredAt() {
      return acquiredAt;
    }
  }
}
