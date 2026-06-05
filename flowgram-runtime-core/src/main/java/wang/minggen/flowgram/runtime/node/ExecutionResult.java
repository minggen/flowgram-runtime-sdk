package wang.minggen.flowgram.runtime.node;

import lombok.Builder;
import lombok.AllArgsConstructor;
import lombok.Value;

import java.util.Collections;
import java.util.Map;

@Value
@Builder
@AllArgsConstructor
public class ExecutionResult {
  Map<String, Object> outputs;

  public Map<String, Object> getOutputs() {
    return outputs == null ? Collections.<String, Object>emptyMap() : outputs;
  }
}
