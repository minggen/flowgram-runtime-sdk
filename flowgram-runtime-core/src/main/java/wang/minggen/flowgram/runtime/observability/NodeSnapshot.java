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
public class NodeSnapshot {
  private String id;
  private String nodeID;
  private Map<String, Object> inputs;
  private Map<String, Object> outputs;
  private Object data;
  private String branch;
  private String error;
  private String stackTrace;
  private String loopID;
  private Integer loopIteration;
  private Object loopItem;

  public NodeSnapshot(String id, String nodeID, Map<String, Object> inputs, Map<String, Object> outputs,
                      Object data, String branch, String error, String stackTrace) {
    this(id, nodeID, inputs, outputs, data, branch, error, stackTrace, null, null, null);
  }
}
