package wang.minggen.flowgram.runtime.observability;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NodeSnapshot {
  private String id;
  private String nodeID;
  private Map<String, Object> inputs;
  private Map<String, Object> outputs;
  private Object data;
  private String branch;
  private String error;
  private String stackTrace;
}
