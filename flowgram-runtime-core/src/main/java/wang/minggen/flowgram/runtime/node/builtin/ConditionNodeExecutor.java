package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.expression.ExpressionContext;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.schema.FlowGramNodeDataAdapter;

import java.util.List;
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
    Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
    String branch = resolveBranch(context);
    outputs.put(RuntimeConstants.NEXT_PORT_ID, branch);
    return new ExecutionResult(outputs, branch);
  }

  private String resolveBranch(ExecutionContext context) {
    Object branches = context.getNodeData().get("branch");
    if (branches instanceof List) {
      for (Object branch : (List<?>) branches) {
        if (!(branch instanceof Map)) {
          continue;
        }
        Map<?, ?> branchMap = (Map<?, ?>) branch;
        if (matchesBranch(context, branchMap)) {
          Object key = branchMap.get("key");
          return key == null ? String.valueOf(branchMap.get("name")) : String.valueOf(key);
        }
      }
      return "else";
    }
    Object conditions = context.getNodeData().get("conditions");
    if (conditions instanceof List) {
      for (Object condition : (List<?>) conditions) {
        if (condition instanceof Map && evaluateCondition(context, ((Map<?, ?>) condition).get("value"))) {
          Object key = ((Map<?, ?>) condition).get("key");
          return key == null ? RuntimeConstants.PORT_TRUE : String.valueOf(key);
        }
      }
      return "else";
    }
    String expression = String.valueOf(context.getNodeData().get(RuntimeConstants.DATA_EXPRESSION));
    Object value = service(context).evaluate(expression, new ExpressionContext(context.getInputs(), context.getState()));
    return Boolean.TRUE.equals(value) ? RuntimeConstants.PORT_TRUE : RuntimeConstants.PORT_FALSE;
  }

  private boolean matchesBranch(ExecutionContext context, Map<?, ?> branch) {
    Object rawConditions = branch.get("conditions");
    if (!(rawConditions instanceof List) || ((List<?>) rawConditions).isEmpty()) {
      return false;
    }
    boolean and = !"or".equalsIgnoreCase(String.valueOf(branch.get("logic")));
    for (Object condition : (List<?>) rawConditions) {
      boolean matched = condition instanceof Map && evaluateCondition(context, ((Map<?, ?>) condition).get("value"));
      if (and && !matched) {
        return false;
      }
      if (!and && matched) {
        return true;
      }
    }
    return and;
  }

  @SuppressWarnings("unchecked")
  private boolean evaluateCondition(ExecutionContext context, Object condition) {
    if (!(condition instanceof Map)) {
      return false;
    }
    Map<String, Object> value = (Map<String, Object>) condition;
    if ("expression".equals(value.get("type"))) {
      Object expression = value.get("content");
      Object result = service(context).evaluate(expression == null ? "" : String.valueOf(expression),
          new ExpressionContext(context.getInputs(), context.getState()));
      return Boolean.TRUE.equals(result);
    }
    Object left = FlowGramNodeDataAdapter.resolveFlowValue(value.get("left"), context.getInputs(), context.getState(),
        service(context));
    Object right = FlowGramNodeDataAdapter.resolveFlowValue(value.get("right"), context.getInputs(), context.getState(),
        service(context));
    String operator = String.valueOf(value.get("operator"));
    return compare(left, operator, right);
  }

  private boolean compare(Object left, String operator, Object right) {
    if ("eq".equals(operator)) {
      return left == null ? right == null : left.equals(right);
    }
    if ("neq".equals(operator)) {
      return !(left == null ? right == null : left.equals(right));
    }
    if ("gt".equals(operator) || "gte".equals(operator) || "lt".equals(operator) || "lte".equals(operator)) {
      int compared = Double.compare(number(left), number(right));
      return ("gt".equals(operator) && compared > 0)
          || ("gte".equals(operator) && compared >= 0)
          || ("lt".equals(operator) && compared < 0)
          || ("lte".equals(operator) && compared <= 0);
    }
    if ("contains".equals(operator) || "not_contains".equals(operator)) {
      boolean contains = left instanceof Iterable
          ? iterableContains((Iterable<?>) left, right)
          : left != null && right != null && String.valueOf(left).contains(String.valueOf(right));
      return "contains".equals(operator) ? contains : !contains;
    }
    if ("in".equals(operator) || "nin".equals(operator)) {
      boolean in = right instanceof Iterable
          ? iterableContains((Iterable<?>) right, left)
          : right != null && left != null && String.valueOf(right).contains(String.valueOf(left));
      return "in".equals(operator) ? in : !in;
    }
    if ("is_empty".equals(operator)) {
      return left == null || "".equals(left) || (left instanceof Map && ((Map<?, ?>) left).isEmpty())
          || (left instanceof Iterable && !((Iterable<?>) left).iterator().hasNext());
    }
    if ("is_not_empty".equals(operator)) {
      return !compare(left, "is_empty", right);
    }
    if ("is_true".equals(operator)) {
      return Boolean.TRUE.equals(left);
    }
    if ("is_false".equals(operator)) {
      return Boolean.FALSE.equals(left);
    }
    return false;
  }

  private boolean iterableContains(Iterable<?> values, Object target) {
    for (Object value : values) {
      if (value == null ? target == null : value.equals(target)) {
        return true;
      }
    }
    return false;
  }

  private double number(Object value) {
    if (value instanceof Number) {
      return ((Number) value).doubleValue();
    }
    return value == null ? 0D : Double.parseDouble(String.valueOf(value));
  }

  private ExpressionService service(ExecutionContext context) {
    return context.getExpressionService() == null ? expressionService : context.getExpressionService();
  }
}
