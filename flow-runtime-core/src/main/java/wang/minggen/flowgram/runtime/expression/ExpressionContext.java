package wang.minggen.flowgram.runtime.expression;

import wang.minggen.flowgram.runtime.domain.state.WorkflowState;
import lombok.Value;

import java.util.Collections;
import java.util.Map;

@Value
public class ExpressionContext {
  Map<String, Object> inputs;
  WorkflowState state;

  public Map<String, Object> getInputs() {
    return inputs == null ? Collections.<String, Object>emptyMap() : inputs;
  }
}
