package wang.minggen.flowgram.runtime.observability;

import wang.minggen.flowgram.runtime.api.WorkflowStateStore;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import wang.minggen.flowgram.runtime.util.Exceptions;
import wang.minggen.flowgram.runtime.util.Jsons;
import wang.minggen.flowgram.runtime.util.Maps;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 运行时可观测性模型的核心类型。
 */
public class ExecutionTrace {
  private static final Logger LOGGER = Logger.getLogger(ExecutionTrace.class.getName());

  private final AtomicLong sequence = new AtomicLong();
  private final AtomicLong version = new AtomicLong();
  private final Map<String, CanvasNodeState> nodes = new LinkedHashMap<String, CanvasNodeState>();
  private final Map<String, List<NodeSnapshot>> snapshots = new LinkedHashMap<String, List<NodeSnapshot>>();
  private final List<ExecutionLog> logs = new ArrayList<ExecutionLog>();
  private final List<ExecutionEvent> events = new ArrayList<ExecutionEvent>();
  private final ExecutionReportBuilder reportBuilder = new ExecutionReportBuilder();
  private final ObservabilityOptions options;
  private final PayloadLimiter payloadLimiter;
  private final WorkflowStateStore stateStore;
  private long workflowStartTime;

  public ExecutionTrace() {
    this(ObservabilityOptions.defaults(), null);
  }

  public ExecutionTrace(ObservabilityOptions options) {
    this(options, null);
  }

  public ExecutionTrace(ObservabilityOptions options, WorkflowStateStore stateStore) {
    this.options = options == null ? ObservabilityOptions.defaults() : options;
    this.payloadLimiter = new PayloadLimiter(this.options);
    this.stateStore = stateStore;
  }

  public synchronized void init(WorkflowSchema schema) {
    nodes.clear();
    snapshots.clear();
    workflowStartTime = System.currentTimeMillis();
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
    nodeStart(taskID, nodeID, nodeType, null, null);
  }

  public synchronized void nodeStart(String taskID, String nodeID, String nodeType,
                                     Map<String, Object> inputs, Object data) {
    nodeStart(taskID, nodeID, nodeType, inputs, data, null, null, null);
  }

  public synchronized void nodeStart(String taskID, String nodeID, String nodeType,
                                     Map<String, Object> inputs, Object data,
                                     String loopID, Integer loopIteration, Object loopItem) {
    CanvasNodeState state = nodeState(nodeID, nodeType);
    state.setStatus(NodeRunState.RUNNING);
    state.setStartTime(System.currentTimeMillis());
    state.setEndTime(0L);
    state.setDurationMs(0L);
    state.setErrorMessage(null);
    version.incrementAndGet();
    String inputSummary = summarize(inputs);
    String dataSummary = summarizeObject(data);
    append(taskID, nodeID, nodeType, "NODE_START", "Node started", null,
        "INFO", 0L, inputSummary, null, copy(inputs), null, copyObject(data), null,
        loopID, loopIteration, loopItem);
    flushCanvasState(taskID);
    LOGGER.info("flowgram node start taskID=" + taskID + " nodeID=" + nodeID + " nodeType=" + nodeType
        + " inputs=" + detail(inputs) + " data=" + dataSummary + " dataDetail=" + detail(data));
  }

  public synchronized void nodeSuccess(String taskID, String nodeID, String nodeType) {
    nodeSuccess(taskID, nodeID, nodeType, null, null);
  }

  public synchronized void nodeSuccess(String taskID, String nodeID, String nodeType,
                                       Map<String, Object> inputs, Map<String, Object> outputs) {
    nodeSuccess(taskID, nodeID, nodeType, inputs, outputs, null, null);
  }

  public synchronized void nodeSuccess(String taskID, String nodeID, String nodeType,
                                       Map<String, Object> inputs, Map<String, Object> outputs,
                                       String branch, Object data) {
    nodeSuccess(taskID, nodeID, nodeType, inputs, outputs, branch, data, null, null, null);
  }

  public synchronized void nodeSuccess(String taskID, String nodeID, String nodeType,
                                       Map<String, Object> inputs, Map<String, Object> outputs,
                                       String branch, Object data, String loopID, Integer loopIteration,
                                       Object loopItem) {
    CanvasNodeState state = nodeState(nodeID, nodeType);
    state.setStatus(NodeRunState.SUCCESS);
    state.setEndTime(System.currentTimeMillis());
    state.setDurationMs(Math.max(0L, state.getEndTime() - state.getStartTime()));
    addSnapshot(nodeID, inputs, outputs, branch, data, null, null, loopID, loopIteration, loopItem);
    version.incrementAndGet();
    String inputSummary = summarize(inputs);
    String outputSummary = summarize(outputs);
    append(taskID, nodeID, nodeType, "NODE_SUCCESS", "Node succeeded", null,
        "INFO", state.getDurationMs(), inputSummary, outputSummary, copy(inputs), copy(outputs), copyObject(data),
        null, loopID, loopIteration, loopItem);
    flushCanvasState(taskID);
    LOGGER.info("flowgram node success taskID=" + taskID + " nodeID=" + nodeID + " nodeType=" + nodeType
        + " durationMs=" + state.getDurationMs() + " branch=" + branch + " inputs=" + detail(inputs)
        + " outputs=" + detail(outputs));
  }

  public synchronized void nodeFailed(String taskID, String nodeID, String nodeType, Throwable throwable) {
    nodeFailed(taskID, nodeID, nodeType, null, null, throwable);
  }

  public synchronized void nodeFailed(String taskID, String nodeID, String nodeType,
                                      Map<String, Object> inputs, Object data, Throwable throwable) {
    nodeFailed(taskID, nodeID, nodeType, inputs, data, throwable, null, null, null);
  }

  public synchronized void nodeFailed(String taskID, String nodeID, String nodeType,
                                      Map<String, Object> inputs, Object data, Throwable throwable,
                                      String loopID, Integer loopIteration, Object loopItem) {
    CanvasNodeState state = nodeState(nodeID, nodeType);
    state.setStatus(NodeRunState.FAILED);
    state.setEndTime(System.currentTimeMillis());
    state.setDurationMs(Math.max(0L, state.getEndTime() - state.getStartTime()));
    state.setErrorMessage(throwable == null ? null : throwable.getMessage());
    String stackTrace = Exceptions.stackTrace(throwable);
    addSnapshot(nodeID, inputs, null, null, data, state.getErrorMessage(), stackTrace, loopID, loopIteration, loopItem);
    version.incrementAndGet();
    String inputSummary = summarize(inputs);
    append(taskID, nodeID, nodeType, "NODE_FAILED", "Node failed", state.getErrorMessage(),
        "ERROR", state.getDurationMs(), inputSummary, null, copy(inputs), null, copyObject(data), stackTrace,
        loopID, loopIteration, loopItem);
    flushCanvasState(taskID);
    LOGGER.log(Level.SEVERE, "flowgram node failed taskID=" + taskID + " nodeID=" + nodeID
        + " nodeType=" + nodeType + " durationMs=" + state.getDurationMs()
        + " inputs=" + detail(inputs) + " data=" + detail(data) + " error=" + state.getErrorMessage(), throwable);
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

  public synchronized Map<String, Object> report(String taskID, Map<String, Object> workflowInputs,
                                                 Map<String, Object> workflowOutputs,
                                                 boolean done, boolean cancelled, Throwable error) {
    return reportBuilder.build(taskID, workflowInputs, workflowOutputs, done, cancelled, error,
        workflowStartTime, nodes, snapshots, payloadLimiter);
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

  private void addSnapshot(String nodeID, Map<String, Object> inputs, Map<String, Object> outputs,
                           String branch, Object data, String error) {
    addSnapshot(nodeID, inputs, outputs, branch, data, error, null);
  }

  private void addSnapshot(String nodeID, Map<String, Object> inputs, Map<String, Object> outputs,
                           String branch, Object data, String error, String stackTrace) {
    addSnapshot(nodeID, inputs, outputs, branch, data, error, stackTrace, null, null, null);
  }

  private void addSnapshot(String nodeID, Map<String, Object> inputs, Map<String, Object> outputs,
                           String branch, Object data, String error, String stackTrace,
                           String loopID, Integer loopIteration, Object loopItem) {
    List<NodeSnapshot> nodeSnapshots = snapshots.get(nodeID);
    if (nodeSnapshots == null) {
      nodeSnapshots = new ArrayList<NodeSnapshot>();
      snapshots.put(nodeID, nodeSnapshots);
    }
    nodeSnapshots.add(new NodeSnapshot(nodeID + "_" + (nodeSnapshots.size() + 1), nodeID,
        limitedMap(inputs), limitedMap(outputs), data == null ? Collections.<String, Object>emptyMap()
            : payloadLimiter.limit(data), branch, error, stackTrace, loopID, loopIteration,
        payloadLimiter.limit(loopItem)));
    while (nodeSnapshots.size() > options.getMaxSnapshotsPerNode()) {
      nodeSnapshots.remove(0);
    }
  }

  private Map<String, Object> copy(Map<String, Object> value) {
    return Maps.copy(value);
  }

  @SuppressWarnings("unchecked")
  private Object copyObject(Object value) {
    if (value instanceof Map) {
      return copy((Map<String, Object>) value);
    }
    return value == null ? Collections.<String, Object>emptyMap() : value;
  }

  private void append(String taskID, String nodeID, String nodeType, String eventType, String message, String errorMessage) {
    append(taskID, nodeID, nodeType, eventType, message, errorMessage, "INFO", 0L, null, null, null, null, null, null,
        null, null, null);
  }

  private void append(String taskID, String nodeID, String nodeType, String eventType, String message, String errorMessage,
                      String level, long durationMs, String inputSummary, String outputSummary,
                      Map<String, Object> inputDetail, Map<String, Object> outputDetail, Object dataDetail,
                      String stackTrace, String loopID, Integer loopIteration, Object loopItem) {
    long currentSequence = sequence.incrementAndGet();
    long timestamp = System.currentTimeMillis();
    ExecutionLog log = new ExecutionLog(currentSequence, timestamp, taskID, nodeID, nodeType, eventType, message, errorMessage);
    log.setTraceID(taskID);
    log.setSpanID(nodeID);
    log.setLevel(level);
    log.setDurationMs(durationMs);
    log.setInputSummary(inputSummary);
    log.setOutputSummary(outputSummary);
    log.setInputDetail(limitedMap(inputDetail));
    log.setOutputDetail(limitedMap(outputDetail));
    log.setDataDetail(payloadLimiter.limit(dataDetail));
    log.setStackTrace(stackTrace);
    log.setLoopID(loopID);
    log.setLoopIteration(loopIteration);
    log.setLoopItem(payloadLimiter.limit(loopItem));
    logs.add(log);
    ExecutionEvent event = new ExecutionEvent(currentSequence, timestamp, taskID, nodeID, nodeType, eventType);
    events.add(event);
    if (stateStore != null) {
      stateStore.appendLog(taskID, log);
      stateStore.appendEvent(taskID, event);
    }
    trim(logs, options.getMaxLogsPerTask());
    trim(events, options.getMaxEventsPerTask());
  }

  private void flushCanvasState(String taskID) {
    if (stateStore != null) {
      stateStore.updateCanvasState(canvasState(taskID, -1L));
    }
  }

  private String summarize(Map<String, Object> value) {
    if (value == null || value.isEmpty()) {
      return "{}";
    }
    return "keys=" + value.keySet() + ", size=" + value.size();
  }

  private String summarizeObject(Object value) {
    if (value == null) {
      return "{}";
    }
    if (value instanceof Map) {
      return summarize((Map<String, Object>) value);
    }
    return String.valueOf(value);
  }

  private String detail(Object value) {
    try {
      return Jsons.toJson(value == null ? Collections.emptyMap() : value);
    } catch (Exception exception) {
      return String.valueOf(value);
    }
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> limitedMap(Map<String, Object> value) {
    Object limited = payloadLimiter.limit(copy(value));
    return limited instanceof Map ? (Map<String, Object>) limited : copy(value);
  }

  private <T> void trim(List<T> values, int maxSize) {
    while (values.size() > maxSize) {
      values.remove(0);
    }
  }
}
