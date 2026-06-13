package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.domain.state.WorkflowState;
import wang.minggen.flowgram.runtime.exception.FlowRuntimeException;
import wang.minggen.flowgram.runtime.exception.RuntimeErrorCode;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.node.NodeTraceContext;
import wang.minggen.flowgram.runtime.schema.FlowGramNodeDataAdapter;
import wang.minggen.flowgram.runtime.util.Maps;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内置节点执行器的节点执行实现。
 */
public class LoopNodeExecutor implements NodeExecutor {
  private final ExpressionService expressionService;

  public LoopNodeExecutor() {
    this(new ExpressionService(RuntimeConstants.DEFAULT_SCRIPT_CACHE_SIZE));
  }

  public LoopNodeExecutor(ExpressionService expressionService) {
    this.expressionService = expressionService;
  }

  @Override
  public String type() {
    return RuntimeConstants.NODE_LOOP;
  }

  @Override
  public ExecutionResult execute(ExecutionContext context) throws Exception {
    if (context.getSubWorkflowExecutor() == null) {
      throw new FlowRuntimeException(RuntimeErrorCode.NODE_EXECUTION_FAILED,
          "Loop node requires a sub workflow executor");
    }
    Object rawItems = FlowGramNodeDataAdapter.resolveFlowValue(
        context.getNodeData().get(RuntimeConstants.DATA_LOOP_FOR),
        context.getInputs(),
        context.getState(),
        service(context));
    List<Object> items = loopItems(rawItems);
    Map<String, List<Object>> collectedOutputs = new LinkedHashMap<String, List<Object>>();
    for (int index = 0; index < items.size(); index++) {
      Object item = items.get(index);
      Map<String, Object> loopVariables = new LinkedHashMap<String, Object>();
      loopVariables.put(RuntimeConstants.LOOP_ITEM, item);
      loopVariables.put(RuntimeConstants.LOOP_INDEX, index);
      WorkflowState state = context.getState();
      if (state != null) {
        state.setVariable(RuntimeConstants.NODE_LOOP_CONTEXT, RuntimeConstants.LOOP_ITEM, item, null, null);
        state.setVariable(RuntimeConstants.NODE_LOOP_CONTEXT, RuntimeConstants.LOOP_INDEX, index, null, null);
      }
      Map<String, Object> iterationInputs = new LinkedHashMap<String, Object>(context.getInputs());
      iterationInputs.put(RuntimeConstants.NODE_LOOP_CONTEXT, loopVariables);
      context.getSubWorkflowExecutor().execute(
          context.getBlocks(),
          context.getEdges(),
          iterationInputs,
          state,
          NodeTraceContext.loop(context.getNodeID(), index, item));
      collectLoopOutputs(context, collectedOutputs);
    }
    Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
    for (Map.Entry<String, List<Object>> entry : collectedOutputs.entrySet()) {
      outputs.put(entry.getKey(), entry.getValue());
    }
    return new ExecutionResult(outputs);
  }

  private void collectLoopOutputs(ExecutionContext context, Map<String, List<Object>> collectedOutputs) {
    Object configuredOutputs = context.getNodeData().get(RuntimeConstants.DATA_LOOP_OUTPUTS);
    if (!(configuredOutputs instanceof Map)) {
      return;
    }
    for (Map.Entry<?, ?> entry : ((Map<?, ?>) configuredOutputs).entrySet()) {
      Object value = FlowGramNodeDataAdapter.resolveFlowValue(entry.getValue(), Maps.emptyLinkedMap(),
          context.getState(), service(context));
      String key = String.valueOf(entry.getKey());
      List<Object> values = collectedOutputs.get(key);
      if (values == null) {
        values = new ArrayList<Object>();
        collectedOutputs.put(key, values);
      }
      values.add(value);
    }
  }

  private List<Object> loopItems(Object rawItems) {
    List<Object> items = new ArrayList<Object>();
    if (rawItems instanceof Iterable) {
      for (Object item : (Iterable<?>) rawItems) {
        items.add(item);
      }
    } else if (rawItems != null && rawItems.getClass().isArray()) {
      int length = java.lang.reflect.Array.getLength(rawItems);
      for (int index = 0; index < length; index++) {
        items.add(java.lang.reflect.Array.get(rawItems, index));
      }
    }
    return items;
  }

  private ExpressionService service(ExecutionContext context) {
    return context.getExpressionService() == null ? expressionService : context.getExpressionService();
  }
}
