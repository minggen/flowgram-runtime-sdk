package wang.minggen.flowgram.runtime.observability;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 运行时可观测性模型的核心类型。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CanvasState {
  private String taskID;
  private long version;
  private Map<String, CanvasNodeState> nodes;
}
