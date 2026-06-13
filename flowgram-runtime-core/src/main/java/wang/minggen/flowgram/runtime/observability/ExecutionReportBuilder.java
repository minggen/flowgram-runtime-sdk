package wang.minggen.flowgram.runtime.observability;

import wang.minggen.flowgram.runtime.core.ReportFields;
import wang.minggen.flowgram.runtime.util.Exceptions;
import wang.minggen.flowgram.runtime.util.Maps;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * FlowGram Runtime 的核心类型。
 */
final class ExecutionReportBuilder {

  Map<String, Object> build(String taskID, Map<String, Object> workflowInputs,
                            Map<String, Object> workflowOutputs, boolean done, boolean cancelled,
                            Throwable error, long workflowStartTime, Map<String, CanvasNodeState> nodes,
                            Map<String, List<NodeSnapshot>> snapshots, PayloadLimiter payloadLimiter) {
    Map<String, Object> report = new LinkedHashMap<String, Object>();
    report.put(ReportFields.ID, taskID);
    report.put(ReportFields.TASK_ID, taskID);
    report.put(ReportFields.INPUTS, payloadLimiter.limit(Maps.copy(workflowInputs)));
    report.put(ReportFields.OUTPUTS, payloadLimiter.limit(Maps.copy(workflowOutputs)));
    report.put(ReportFields.WORKFLOW_STATUS, workflowStatus(done, cancelled, error, workflowStartTime));
    report.put(ReportFields.REPORTS, nodeReports(nodes, snapshots));
    report.put(ReportFields.MESSAGES, messages(error));
    return report;
  }

  private Map<String, Object> nodeReports(Map<String, CanvasNodeState> nodes,
                                          Map<String, List<NodeSnapshot>> snapshots) {
    Map<String, Object> reports = new LinkedHashMap<String, Object>();
    for (Map.Entry<String, CanvasNodeState> entry : nodes.entrySet()) {
      CanvasNodeState state = entry.getValue();
      Map<String, Object> report = new LinkedHashMap<String, Object>();
      report.put(ReportFields.ID, state.getNodeID());
      report.put(ReportFields.STATUS, workflowStatus(state.getStatus()));
      report.put(ReportFields.TERMINATED, terminated(state.getStatus()));
      report.put(ReportFields.START_TIME, state.getStartTime());
      report.put(ReportFields.END_TIME, state.getEndTime());
      report.put(ReportFields.TIME_COST, state.getDurationMs());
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
    status.put(ReportFields.STATUS, error == null ? (cancelled ? "canceled" : (done ? "succeeded" : "processing")) : "failed");
    status.put(ReportFields.TERMINATED, done || cancelled || error != null);
    status.put(ReportFields.START_TIME, workflowStartTime);
    status.put(ReportFields.END_TIME, done || cancelled || error != null ? now : 0L);
    status.put(ReportFields.TIME_COST, Math.max(0L, now - workflowStartTime));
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
    messages.put(ReportFields.LOG, Collections.emptyList());
    messages.put(ReportFields.INFO, Collections.emptyList());
    messages.put(ReportFields.DEBUG, Collections.emptyList());
    messages.put(ReportFields.WARNING, Collections.emptyList());
    List<Map<String, Object>> errors = new ArrayList<Map<String, Object>>();
    if (error != null) {
      Map<String, Object> message = new LinkedHashMap<String, Object>();
      message.put(ReportFields.MESSAGE, error.getMessage());
      message.put(ReportFields.STACK_TRACE, Exceptions.stackTrace(error));
      message.put(ReportFields.TIMESTAMP, System.currentTimeMillis());
      errors.add(message);
    }
    messages.put(ReportFields.ERROR, errors);
    return messages;
  }
}
