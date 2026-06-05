package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskReport {

  private String taskID;
  private CanvasState canvasState;
  private List<ExecutionLog> logs;
  private List<ExecutionEvent> events;
}
