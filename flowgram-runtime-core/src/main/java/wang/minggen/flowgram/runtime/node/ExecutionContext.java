package wang.minggen.flowgram.runtime.node;

import wang.minggen.flowgram.runtime.domain.state.WorkflowState;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.Map;

@Value
@Builder
public class ExecutionContext {
  String taskID;
  String nodeID;
  String nodeType;
  Map<String, Object> nodeData;
  Map<String, Object> inputs;
  WorkflowState state;
  ExpressionService expressionService;

  public Map<String, Object> getNodeData() {
    return nodeData == null ? Collections.<String, Object>emptyMap() : nodeData;
  }

  public Map<String, Object> getInputs() {
    return inputs == null ? Collections.<String, Object>emptyMap() : inputs;
  }
}
