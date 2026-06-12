package wang.minggen.flowgram.runtime.api.store;

import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;

import java.util.List;

public interface TraceStore {
  void appendLog(String taskID, ExecutionLog log);

  List<ExecutionLog> logs(String taskID, long sinceSequence);

  void appendEvent(String taskID, ExecutionEvent event);

  List<ExecutionEvent> events(String taskID, long sinceSequence);

  void updateCanvasState(CanvasState canvasState);

  CanvasState canvasState(String taskID, long sinceVersion);
}
