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

/**
 * 节点执行契约的核心类型。
 */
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

  /**
   * 节点数据对执行器始终呈现为空 Map 或真实值，避免执行器反复处理 null。
   */
  public Map<String, Object> getNodeData() {
    return nodeData == null ? Collections.<String, Object>emptyMap() : nodeData;
  }

  /**
   * 输入参数对执行器始终呈现为空 Map 或真实值，保留 Lombok 无法表达的默认值语义。
   */
  public Map<String, Object> getInputs() {
    return inputs == null ? Collections.<String, Object>emptyMap() : inputs;
  }

  /**
   * 未显式传入取消令牌时使用本地空令牌，保证节点执行流程可以统一检查取消状态。
   */
  public CancellationToken getCancellationToken() {
    return cancellationToken == null ? NONE : cancellationToken;
  }

  /**
   * 子流程节点集合默认为空列表，调用方无需为普通节点额外判空。
   */
  public List<WorkflowNodeSchema> getBlocks() {
    return blocks == null ? Collections.<WorkflowNodeSchema>emptyList() : blocks;
  }

  /**
   * 子流程连线集合默认为空列表，便于嵌套工作流执行器直接遍历。
   */
  public List<WorkflowEdgeSchema> getEdges() {
    return edges == null ? Collections.<WorkflowEdgeSchema>emptyList() : edges;
  }
}
