package wang.minggen.flowgram.runtime.observability;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CanvasState {
  private String taskID;
  private long version;
  private Map<String, CanvasNodeState> nodes;
}
