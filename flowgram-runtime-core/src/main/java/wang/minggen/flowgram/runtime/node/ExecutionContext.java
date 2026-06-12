package wang.minggen.flowgram.runtime.node;

import wang.minggen.flowgram.runtime.domain.state.WorkflowState;
import wang.minggen.flowgram.runtime.api.CancellationToken;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Value
@Builder
public class ExecutionContext {
  private static final CancellationToken NONE = new CancellationToken();

  String taskID;
  String nodeID;
  String nodeType;
  Map<String, Object> nodeData;
  Map<String, Object> inputs;
  WorkflowState state;
  CancellationToken cancellationToken;
  ExpressionService expressionService;
  List<WorkflowNodeSchema> blocks;
  List<WorkflowEdgeSchema> edges;
  SubWorkflowExecutor subWorkflowExecutor;

  public Map<String, Object> getNodeData() {
    return nodeData == null ? Collections.<String, Object>emptyMap() : nodeData;
  }

  public Map<String, Object> getInputs() {
    return inputs == null ? Collections.<String, Object>emptyMap() : inputs;
  }

  public CancellationToken getCancellationToken() {
    return cancellationToken == null ? NONE : cancellationToken;
  }

  public List<WorkflowNodeSchema> getBlocks() {
    return blocks == null ? Collections.<WorkflowNodeSchema>emptyList() : blocks;
  }

  public List<WorkflowEdgeSchema> getEdges() {
    return edges == null ? Collections.<WorkflowEdgeSchema>emptyList() : edges;
  }
}
