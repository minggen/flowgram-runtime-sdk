package wang.minggen.flowgram.runtime.observability;

import com.fasterxml.jackson.databind.ObjectMapper;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ExecutionTrace {
  private static final Logger LOGGER = Logger.getLogger(ExecutionTrace.class.getName());
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private final AtomicLong sequence = new AtomicLong();
  private final AtomicLong version = new AtomicLong();
  private final Map<String, CanvasNodeState> nodes = new LinkedHashMap<String, CanvasNodeState>();
  private final Map<String, List<NodeSnapshot>> snapshots = new LinkedHashMap<String, List<NodeSnapshot>>();
  private final List<ExecutionLog> logs = new ArrayList<ExecutionLog>();
  private final List<ExecutionEvent> events = new ArrayList<ExecutionEvent>();
  private long workflowStartTime;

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
        "INFO", 0L, inputSummary, null, copy(inputs), null, copyObject(data), null);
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
    CanvasNodeState state = nodeState(nodeID, nodeType);
    state.setStatus(NodeRunState.SUCCESS);
    state.setEndTime(System.currentTimeMillis());
    state.setDurationMs(Math.max(0L, state.getEndTime() - state.getStartTime()));
    addSnapshot(nodeID, inputs, outputs, branch, data, null);
    version.incrementAndGet();
    String inputSummary = summarize(inputs);
    String outputSummary = summarize(outputs);
    append(taskID, nodeID, nodeType, "NODE_SUCCESS", "Node succeeded", null,
        "INFO", state.getDurationMs(), inputSummary, outputSummary, copy(inputs), copy(outputs), copyObject(data),
        null);
    LOGGER.info("flowgram node success taskID=" + taskID + " nodeID=" + nodeID + " nodeType=" + nodeType
        + " durationMs=" + state.getDurationMs() + " branch=" + branch + " inputs=" + detail(inputs)
        + " outputs=" + detail(outputs));
  }

  public synchronized void nodeFailed(String taskID, String nodeID, String nodeType, Throwable throwable) {
    nodeFailed(taskID, nodeID, nodeType, null, null, throwable);
  }

  public synchronized void nodeFailed(String taskID, String nodeID, String nodeType,
                                      Map<String, Object> inputs, Object data, Throwable throwable) {
    CanvasNodeState state = nodeState(nodeID, nodeType);
    state.setStatus(NodeRunState.FAILED);
    state.setEndTime(System.currentTimeMillis());
    state.setDurationMs(Math.max(0L, state.getEndTime() - state.getStartTime()));
    state.setErrorMessage(throwable == null ? null : throwable.getMessage());
    String stackTrace = stackTrace(throwable);
    addSnapshot(nodeID, inputs, null, null, data, state.getErrorMessage(), stackTrace);
    version.incrementAndGet();
    String inputSummary = summarize(inputs);
    append(taskID, nodeID, nodeType, "NODE_FAILED", "Node failed", state.getErrorMessage(),
        "ERROR", state.getDurationMs(), inputSummary, null, copy(inputs), null, copyObject(data), stackTrace);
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
    Map<String, Object> report = new LinkedHashMap<String, Object>();
    report.put("id", taskID);
    report.put("taskID", taskID);
    report.put("inputs", workflowInputs == null ? Collections.<String, Object>emptyMap() : workflowInputs);
    report.put("outputs", workflowOutputs == null ? Collections.<String, Object>emptyMap() : workflowOutputs);
    report.put("workflowStatus", workflowStatus(done, cancelled, error));
    report.put("reports", nodeReports());
    report.put("messages", messages(error));
    return report;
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
    List<NodeSnapshot> nodeSnapshots = snapshots.get(nodeID);
    if (nodeSnapshots == null) {
      nodeSnapshots = new ArrayList<NodeSnapshot>();
      snapshots.put(nodeID, nodeSnapshots);
    }
    nodeSnapshots.add(new NodeSnapshot(nodeID + "_" + (nodeSnapshots.size() + 1), nodeID,
        copy(inputs), copy(outputs), data == null ? Collections.<String, Object>emptyMap() : data, branch, error,
        stackTrace));
  }

  private Map<String, Object> nodeReports() {
    Map<String, Object> reports = new LinkedHashMap<String, Object>();
    for (Map.Entry<String, CanvasNodeState> entry : nodes.entrySet()) {
      CanvasNodeState state = entry.getValue();
      Map<String, Object> report = new LinkedHashMap<String, Object>();
      report.put("id", state.getNodeID());
      report.put("status", workflowStatus(state.getStatus()));
      report.put("terminated", terminated(state.getStatus()));
      report.put("startTime", state.getStartTime());
      report.put("endTime", state.getEndTime());
      report.put("timeCost", state.getDurationMs());
      List<NodeSnapshot> nodeSnapshots = snapshots.get(state.getNodeID());
      report.put("snapshots", nodeSnapshots == null ? Collections.<NodeSnapshot>emptyList() : nodeSnapshots);
      reports.put(state.getNodeID(), report);
    }
    return reports;
  }

  private Map<String, Object> workflowStatus(boolean done, boolean cancelled, Throwable error) {
    long now = System.currentTimeMillis();
    Map<String, Object> status = new LinkedHashMap<String, Object>();
    status.put("status", error == null ? (cancelled ? "canceled" : (done ? "succeeded" : "processing")) : "failed");
    status.put("terminated", done || cancelled || error != null);
    status.put("startTime", workflowStartTime);
    status.put("endTime", done || cancelled || error != null ? now : 0L);
    status.put("timeCost", Math.max(0L, now - workflowStartTime));
    return status;
  }

  private String workflowStatus(NodeRunState status) {
    if (status == NodeRunState.RUNNING) {
      return "processing";
    }
    if (status == NodeRunState.SUCCESS) {
      return "succeeded";
    }
    if (status == NodeRunState.FAILED) {
      return "failed";
    }
    return "pending";
  }

  private boolean terminated(NodeRunState status) {
    return status == NodeRunState.SUCCESS || status == NodeRunState.FAILED;
  }

  private Map<String, Object> messages(Throwable error) {
    Map<String, Object> messages = new LinkedHashMap<String, Object>();
    messages.put("log", Collections.emptyList());
    messages.put("info", Collections.emptyList());
    messages.put("debug", Collections.emptyList());
    messages.put("warning", Collections.emptyList());
    List<Map<String, Object>> errors = new ArrayList<Map<String, Object>>();
    if (error != null) {
      Map<String, Object> message = new LinkedHashMap<String, Object>();
      message.put("message", error.getMessage());
      message.put("stackTrace", stackTrace(error));
      message.put("timestamp", System.currentTimeMillis());
      errors.add(message);
    }
    messages.put("error", errors);
    return messages;
  }

  private Map<String, Object> copy(Map<String, Object> value) {
    return value == null ? Collections.<String, Object>emptyMap() : new LinkedHashMap<String, Object>(value);
  }

  @SuppressWarnings("unchecked")
  private Object copyObject(Object value) {
    if (value instanceof Map) {
      return copy((Map<String, Object>) value);
    }
    return value == null ? Collections.<String, Object>emptyMap() : value;
  }

  private void append(String taskID, String nodeID, String nodeType, String eventType, String message, String errorMessage) {
    append(taskID, nodeID, nodeType, eventType, message, errorMessage, "INFO", 0L, null, null, null, null, null, null);
  }

  private void append(String taskID, String nodeID, String nodeType, String eventType, String message, String errorMessage,
                      String level, long durationMs, String inputSummary, String outputSummary,
                      Map<String, Object> inputDetail, Map<String, Object> outputDetail, Object dataDetail,
                      String stackTrace) {
    long currentSequence = sequence.incrementAndGet();
    long timestamp = System.currentTimeMillis();
    ExecutionLog log = new ExecutionLog(currentSequence, timestamp, taskID, nodeID, nodeType, eventType, message, errorMessage);
    log.setTraceID(taskID);
    log.setSpanID(nodeID);
    log.setLevel(level);
    log.setDurationMs(durationMs);
    log.setInputSummary(inputSummary);
    log.setOutputSummary(outputSummary);
    log.setInputDetail(inputDetail);
    log.setOutputDetail(outputDetail);
    log.setDataDetail(dataDetail);
    log.setStackTrace(stackTrace);
    logs.add(log);
    events.add(new ExecutionEvent(currentSequence, timestamp, taskID, nodeID, nodeType, eventType));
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
      return MAPPER.writeValueAsString(value == null ? Collections.emptyMap() : value);
    } catch (Exception exception) {
      return String.valueOf(value);
    }
  }

  private String stackTrace(Throwable throwable) {
    if (throwable == null) {
      return null;
    }
    StringWriter writer = new StringWriter();
    throwable.printStackTrace(new PrintWriter(writer));
    return writer.toString();
  }
}
