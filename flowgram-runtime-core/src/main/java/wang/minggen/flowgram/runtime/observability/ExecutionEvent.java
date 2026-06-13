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
public class ExecutionEvent {
  private long sequence;
  private long timestamp;
  private String taskID;
  private String nodeID;
  private String nodeType;
  private String eventType;
}
