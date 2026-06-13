package wang.minggen.flowgram.runtime.node;

import wang.minggen.flowgram.runtime.domain.state.WorkflowState;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;

import java.util.List;
import java.util.Map;

/**
 * 节点执行契约的扩展契约。
 */
public interface SubWorkflowExecutor {

  Map<String, Object> execute(List<WorkflowNodeSchema> nodes, List<WorkflowEdgeSchema> edges,
                              Map<String, Object> inputs, WorkflowState state,
                              NodeTraceContext traceContext) throws Exception;
}
