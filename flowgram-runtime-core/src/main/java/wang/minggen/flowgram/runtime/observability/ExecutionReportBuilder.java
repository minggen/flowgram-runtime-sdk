package wang.minggen.flowgram.runtime.observability;

import wang.minggen.flowgram.runtime.util.Exceptions;
import wang.minggen.flowgram.runtime.util.Maps;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ExecutionReportBuilder {

  Map<String, Object> build(String taskID, Map<String, Object> workflowInputs,
                            Map<String, Object> workflowOutputs, boolean done, boolean cancelled,
                            Throwable error, long workflowStartTime, Map<String, CanvasNodeState> nodes,
                            Map<String, List<NodeSnapshot>> snapshots, PayloadLimiter payloadLimiter) {
    Map<String, Object> report = new LinkedHashMap<String, Object>();
    report.put("id", taskID);
    report.put("taskID", taskID);
    report.put("inputs", payloadLimiter.limit(Maps.copy(workflowInputs)));
    report.put("outputs", payloadLimiter.limit(Maps.copy(workflowOutputs)));
    report.put("workflowStatus", workflowStatus(done, cancelled, error, workflowStartTime));
    report.put("reports", nodeReports(nodes, snapshots));
    report.put("messages", messages(error));
    return report;
  }

  private Map<String, Object> nodeReports(Map<String, CanvasNodeState> nodes,
                                          Map<String, List<NodeSnapshot>> snapshots) {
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

  private Map<String, Object> workflowStatus(boolean done, boolean cancelled, Throwable error,
                                             long workflowStartTime) {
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
      message.put("stackTrace", Exceptions.stackTrace(error));
      message.put("timestamp", System.currentTimeMillis());
      errors.add(message);
    }
    messages.put("error", errors);
    return messages;
  }
}
