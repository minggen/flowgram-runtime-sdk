package wang.minggen.flowgram.runtime.node;

import lombok.Builder;
import lombok.AllArgsConstructor;
import lombok.Value;

import java.util.Collections;
import java.util.Map;

/**
 * 节点执行契约的响应结果对象。
 */
@Value
@Builder
@AllArgsConstructor
public class ExecutionResult {
  Map<String, Object> outputs;
  String branch;

  public Map<String, Object> getOutputs() {
    return outputs == null ? Collections.<String, Object>emptyMap() : outputs;
  }

  public ExecutionResult(Map<String, Object> outputs) {
    this(outputs, null);
  }
}
