package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.expression.ExpressionContext;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 内置节点执行器的节点执行实现。
 */
public class AssignNodeExecutor implements NodeExecutor {
  private final ExpressionService expressionService;

  public AssignNodeExecutor() {
    this(new ExpressionService(RuntimeConstants.DEFAULT_SCRIPT_CACHE_SIZE));
  }

  public AssignNodeExecutor(ExpressionService expressionService) {
    this.expressionService = expressionService;
  }

  @Override
  public String type() {
    return RuntimeConstants.NODE_ASSIGN;
  }

  @Override
  public ExecutionResult execute(ExecutionContext context) {
    Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
    Object configuredAssignments = context.getNodeData().get(RuntimeConstants.DATA_ASSIGNMENTS);
    if (!(configuredAssignments instanceof Map)) {
      return new ExecutionResult(outputs);
    }
    Map<?, ?> assignments = (Map<?, ?>) configuredAssignments;
    for (Map.Entry<?, ?> entry : assignments.entrySet()) {
      String key = String.valueOf(entry.getKey());
      Object value = service(context).resolveValue(entry.getValue(), expressionContext(context));
      writePath(outputs, key, value);
      if (context.getState() != null) {
        String stateKey = firstPathSegment(key);
        context.getState().setVariable(context.getNodeID(), stateKey, outputs.get(stateKey), null, null);
      }
    }
    return new ExecutionResult(outputs);
  }

  private ExpressionService service(ExecutionContext context) {
    return context.getExpressionService() == null ? expressionService : context.getExpressionService();
  }

  private ExpressionContext expressionContext(ExecutionContext context) {
    return new ExpressionContext(context.getInputs(), context.getState());
  }

  @SuppressWarnings("unchecked")
  private void writePath(Map<String, Object> outputs, String path, Object value) {
    String[] parts = path.split("\\.");
    Map<String, Object> current = outputs;
    for (int index = 0; index < parts.length - 1; index++) {
      Object child = current.get(parts[index]);
      if (!(child instanceof Map)) {
        child = new LinkedHashMap<String, Object>();
        current.put(parts[index], child);
      }
      current = (Map<String, Object>) child;
    }
    current.put(parts[parts.length - 1], value);
  }

  private String firstPathSegment(String path) {
    int separator = path.indexOf('.');
    return separator < 0 ? path : path.substring(0, separator);
  }
}
