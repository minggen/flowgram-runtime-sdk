package wang.minggen.flowgram.runtime.observability;

import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

public class ExecutionTrace {
  private final AtomicLong sequence = new AtomicLong();
  private final AtomicLong version = new AtomicLong();
  private final Map<String, CanvasNodeState> nodes = new LinkedHashMap<String, CanvasNodeState>();
  private final List<ExecutionLog> logs = new ArrayList<ExecutionLog>();
  private final List<ExecutionEvent> events = new ArrayList<ExecutionEvent>();

  public synchronized void init(WorkflowSchema schema) {
    nodes.clear();
    if (schema == null || schema.getNodes() == null) {
      return;
    }
    for (WorkflowNodeSchema node : schema.getNodes()) {
      nodes.put(node.getId(), new CanvasNodeState(
          node.getId(), node.getType(), NodeRunState.PENDING, 0L, 0L, 0L, null));
    }
    version.incrementAndGet();
  }

  public synchronized void nodeStart(String taskID, String nodeID, String nodeType) {
    CanvasNodeState state = nodeState(nodeID, nodeType);
    state.setStatus(NodeRunState.RUNNING);
    state.setStartTime(System.currentTimeMillis());
    state.setEndTime(0L);
    state.setDurationMs(0L);
    state.setErrorMessage(null);
    version.incrementAndGet();
    append(taskID, nodeID, nodeType, "NODE_START", "Node started", null);
  }

  public synchronized void nodeSuccess(String taskID, String nodeID, String nodeType) {
    nodeSuccess(taskID, nodeID, nodeType, null, null);
  }

  public synchronized void nodeSuccess(String taskID, String nodeID, String nodeType,
                                       Map<String, Object> inputs, Map<String, Object> outputs) {
    CanvasNodeState state = nodeState(nodeID, nodeType);
    state.setStatus(NodeRunState.SUCCESS);
    state.setEndTime(System.currentTimeMillis());
    state.setDurationMs(Math.max(0L, state.getEndTime() - state.getStartTime()));
    version.incrementAndGet();
    append(taskID, nodeID, nodeType, "NODE_SUCCESS", "Node succeeded", null,
        "INFO", state.getDurationMs(), summarize(inputs), summarize(outputs));
  }

  public synchronized void nodeFailed(String taskID, String nodeID, String nodeType, Throwable throwable) {
    CanvasNodeState state = nodeState(nodeID, nodeType);
    state.setStatus(NodeRunState.FAILED);
    state.setEndTime(System.currentTimeMillis());
    state.setDurationMs(Math.max(0L, state.getEndTime() - state.getStartTime()));
    state.setErrorMessage(throwable == null ? null : throwable.getMessage());
    version.incrementAndGet();
    append(taskID, nodeID, nodeType, "NODE_FAILED", "Node failed", state.getErrorMessage(),
        "ERROR", state.getDurationMs(), null, null);
  }

  public synchronized CanvasState canvasState(String taskID, long sinceVersion) {
    Map<String, CanvasNodeState> snapshot = new LinkedHashMap<String, CanvasNodeState>();
    for (Map.Entry<String, CanvasNodeState> entry : nodes.entrySet()) {
      CanvasNodeState state = entry.getValue();
      snapshot.put(entry.getKey(), new CanvasNodeState(
          state.getNodeID(),
          state.getNodeType(),
          state.getStatus(),
          state.getStartTime(),
          state.getEndTime(),
          state.getDurationMs(),
          state.getErrorMessage()));
    }
    return new CanvasState(taskID, version.get(), snapshot);
  }

  public synchronized List<ExecutionLog> logs(long sinceSequence) {
    List<ExecutionLog> result = new ArrayList<ExecutionLog>();
    for (ExecutionLog log : logs) {
      if (log.getSequence() > sinceSequence) {
        result.add(log);
      }
    }
    return result;
  }

  public synchronized List<ExecutionEvent> events(long sinceSequence) {
    List<ExecutionEvent> result = new ArrayList<ExecutionEvent>();
    for (ExecutionEvent event : events) {
      if (event.getSequence() > sinceSequence) {
        result.add(event);
      }
    }
    return result;
  }

  private CanvasNodeState nodeState(String nodeID, String nodeType) {
    CanvasNodeState state = nodes.get(nodeID);
    if (state == null) {
      state = new CanvasNodeState(nodeID, nodeType, NodeRunState.PENDING, 0L, 0L, 0L, null);
      nodes.put(nodeID, state);
    }
    return state;
  }

  private void append(String taskID, String nodeID, String nodeType, String eventType, String message, String errorMessage) {
    append(taskID, nodeID, nodeType, eventType, message, errorMessage, "INFO", 0L, null, null);
  }

  private void append(String taskID, String nodeID, String nodeType, String eventType, String message, String errorMessage,
                      String level, long durationMs, String inputSummary, String outputSummary) {
    long currentSequence = sequence.incrementAndGet();
    long timestamp = System.currentTimeMillis();
    ExecutionLog log = new ExecutionLog(currentSequence, timestamp, taskID, nodeID, nodeType, eventType, message, errorMessage);
    log.setTraceID(taskID);
    log.setSpanID(nodeID);
    log.setLevel(level);
    log.setDurationMs(durationMs);
    log.setInputSummary(inputSummary);
    log.setOutputSummary(outputSummary);
    logs.add(log);
    events.add(new ExecutionEvent(currentSequence, timestamp, taskID, nodeID, nodeType, eventType));
  }

  private String summarize(Map<String, Object> value) {
    if (value == null || value.isEmpty()) {
      return "{}";
    }
    return "keys=" + value.keySet() + ", size=" + value.size();
  }
}
