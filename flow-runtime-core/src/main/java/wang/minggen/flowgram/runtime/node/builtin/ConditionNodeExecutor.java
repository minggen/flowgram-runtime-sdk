package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.expression.ExpressionContext;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;

import java.util.LinkedHashMap;
import java.util.Map;

public class ConditionNodeExecutor implements NodeExecutor {
  private final ExpressionService expressionService;

  public ConditionNodeExecutor() {
    this(new ExpressionService(RuntimeConstants.DEFAULT_SCRIPT_CACHE_SIZE));
  }

  public ConditionNodeExecutor(ExpressionService expressionService) {
    this.expressionService = expressionService;
  }

  @Override
  public String type() {
    return RuntimeConstants.NODE_CONDITION;
  }

  @Override
  public ExecutionResult execute(ExecutionContext context) {
    String expression = String.valueOf(context.getNodeData().get(RuntimeConstants.DATA_EXPRESSION));
    Object value = service(context).evaluate(expression, new ExpressionContext(context.getInputs(), context.getState()));

    Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
    outputs.put(RuntimeConstants.NEXT_PORT_ID, Boolean.TRUE.equals(value)
        ? RuntimeConstants.PORT_TRUE
        : RuntimeConstants.PORT_FALSE);
    return new ExecutionResult(outputs);
  }

  private ExpressionService service(ExecutionContext context) {
    return context.getExpressionService() == null ? expressionService : context.getExpressionService();
  }
}
