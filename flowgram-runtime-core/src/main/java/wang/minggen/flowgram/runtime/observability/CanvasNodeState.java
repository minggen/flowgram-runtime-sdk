package wang.minggen.flowgram.runtime.observability;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 运行时可观测性模型的核心类型。
 */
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
