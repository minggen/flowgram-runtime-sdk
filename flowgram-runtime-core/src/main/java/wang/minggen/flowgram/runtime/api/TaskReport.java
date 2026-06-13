package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.core.ReportFields;
import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工作流运行时 API 的核心类型。
 */
@Data
@NoArgsConstructor
public class TaskReport {

  private String taskID;
  private CanvasState canvasState;
  private List<ExecutionLog> logs;
  private List<ExecutionEvent> events;
  private String id;
  private Map<String, Object> inputs;
  private Map<String, Object> outputs;
  private Map<String, Object> workflowStatus;
  private Map<String, Object> reports;
  private Map<String, Object> messages;

  @SuppressWarnings("unchecked")
  public TaskReport(String taskID, CanvasState canvasState, List<ExecutionLog> logs,
                    List<ExecutionEvent> events, Map<String, Object> flowGramReport) {
    this.taskID = taskID;
    this.canvasState = canvasState;
    this.logs = logs == null ? Collections.<ExecutionLog>emptyList() : logs;
    this.events = events == null ? Collections.<ExecutionEvent>emptyList() : events;
    this.id = String.valueOf(flowGramReport.get(ReportFields.ID));
    this.inputs = mapValue(flowGramReport.get(ReportFields.INPUTS));
    this.outputs = mapValue(flowGramReport.get(ReportFields.OUTPUTS));
    this.workflowStatus = mapValue(flowGramReport.get(ReportFields.WORKFLOW_STATUS));
    this.reports = mapValue(flowGramReport.get(ReportFields.REPORTS));
    this.messages = mapValue(flowGramReport.get(ReportFields.MESSAGES));
  }

  public TaskReport(String taskID, CanvasState canvasState, List<ExecutionLog> logs,
                    List<ExecutionEvent> events) {
    this.taskID = taskID;
    this.canvasState = canvasState;
    this.logs = logs == null ? Collections.<ExecutionLog>emptyList() : logs;
    this.events = events == null ? Collections.<ExecutionEvent>emptyList() : events;
    this.inputs = new LinkedHashMap<String, Object>();
    this.outputs = new LinkedHashMap<String, Object>();
    this.workflowStatus = new LinkedHashMap<String, Object>();
    this.reports = new LinkedHashMap<String, Object>();
    this.messages = new LinkedHashMap<String, Object>();
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> mapValue(Object value) {
    return value instanceof Map
        ? (Map<String, Object>) value
        : new LinkedHashMap<String, Object>();
  }
}
