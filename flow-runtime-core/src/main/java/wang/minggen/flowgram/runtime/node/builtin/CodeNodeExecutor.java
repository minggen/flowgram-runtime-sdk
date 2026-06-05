package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.expression.ExpressionContext;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;

import java.util.LinkedHashMap;
import java.util.Map;

public class CodeNodeExecutor implements NodeExecutor {
  private final ExpressionService expressionService;

  public CodeNodeExecutor() {
    this(new ExpressionService(RuntimeConstants.DEFAULT_SCRIPT_CACHE_SIZE));
  }

  public CodeNodeExecutor(ExpressionService expressionService) {
    this.expressionService = expressionService;
  }

  @Override
  public String type() {
    return RuntimeConstants.NODE_CODE;
  }

  @Override
  public ExecutionResult execute(ExecutionContext context) {
    String script = String.valueOf(context.getNodeData().get(RuntimeConstants.DATA_SCRIPT));
    String outputKey = String.valueOf(context.getNodeData().containsKey(RuntimeConstants.DATA_OUTPUT_KEY)
        ? context.getNodeData().get(RuntimeConstants.DATA_OUTPUT_KEY)
        : RuntimeConstants.DEFAULT_CODE_OUTPUT_KEY);
    Object value = service(context).evaluate(script, new ExpressionContext(context.getInputs(), context.getState()));
    Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
    outputs.put(outputKey, value);
    if (context.getState() != null) {
      context.getState().setVariable(context.getNodeID(), outputKey, value, null, null);
    }
    return new ExecutionResult(outputs);
  }

  private ExpressionService service(ExecutionContext context) {
    return context.getExpressionService() == null ? expressionService : context.getExpressionService();
  }
}
