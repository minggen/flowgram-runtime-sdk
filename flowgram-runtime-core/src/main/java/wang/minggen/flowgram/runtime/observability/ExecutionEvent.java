package wang.minggen.flowgram.runtime.observability;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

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
