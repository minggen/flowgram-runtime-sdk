package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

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
    this.logs = logs;
    this.events = events;
    this.id = String.valueOf(flowGramReport.get("id"));
    this.inputs = (Map<String, Object>) flowGramReport.get("inputs");
    this.outputs = (Map<String, Object>) flowGramReport.get("outputs");
    this.workflowStatus = (Map<String, Object>) flowGramReport.get("workflowStatus");
    this.reports = (Map<String, Object>) flowGramReport.get("reports");
    this.messages = (Map<String, Object>) flowGramReport.get("messages");
  }

  public TaskReport(String taskID, CanvasState canvasState, List<ExecutionLog> logs,
                    List<ExecutionEvent> events) {
    this.taskID = taskID;
    this.canvasState = canvasState;
    this.logs = logs;
    this.events = events;
  }
}
