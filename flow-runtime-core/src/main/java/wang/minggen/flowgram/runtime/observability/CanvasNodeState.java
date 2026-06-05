package wang.minggen.flowgram.runtime.observability;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CanvasNodeState {
  private String nodeID;
  private String nodeType;
  private NodeRunState status;
  private long startTime;
  private long endTime;
  private long durationMs;
  private String errorMessage;
}
