package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.FlowValueFields;
import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.expression.ExpressionContext;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.schema.FlowGramNodeDataAdapter;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 内置节点执行器的节点执行实现。
 */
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
    String script = script(context.getNodeData());
    String outputKey = String.valueOf(context.getNodeData().containsKey(RuntimeConstants.DATA_OUTPUT_KEY)
        ? context.getNodeData().get(RuntimeConstants.DATA_OUTPUT_KEY)
        : RuntimeConstants.DEFAULT_CODE_OUTPUT_KEY);
    Map<String, Object> scriptInputs = new LinkedHashMap<String, Object>(context.getInputs());
    scriptInputs.putAll(FlowGramNodeDataAdapter.resolveInputsValues(context.getNodeData().get(FlowValueFields.INPUTS_VALUES),
        context.getInputs(), context.getState(), service(context)));
    Object value = service(context).evaluate(script, new ExpressionContext(scriptInputs, context.getState()));
    Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
    if (value instanceof Map) {
      for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
        outputs.put(String.valueOf(entry.getKey()), entry.getValue());
      }
    } else {
      outputs.put(outputKey, value);
    }
    if (context.getState() != null) {
      for (Map.Entry<String, Object> entry : outputs.entrySet()) {
        context.getState().setVariable(context.getNodeID(), entry.getKey(), entry.getValue(), null, null);
      }
    }
    return new ExecutionResult(outputs);
  }

  private String script(Map<String, Object> data) {
    Object configuredScript = data.get(RuntimeConstants.DATA_SCRIPT);
    if (configuredScript instanceof Map) {
      Object content = ((Map<?, ?>) configuredScript).get(FlowValueFields.CONTENT);
      return content == null ? "" : String.valueOf(content);
    }
    return configuredScript == null ? "" : String.valueOf(configuredScript);
  }

  private ExpressionService service(ExecutionContext context) {
    return context.getExpressionService() == null ? expressionService : context.getExpressionService();
  }
}
