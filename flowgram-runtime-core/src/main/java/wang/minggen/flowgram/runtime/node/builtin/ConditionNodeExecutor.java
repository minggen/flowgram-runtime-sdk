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

/**
 * 内置节点执行器的节点执行实现。
 */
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
    Object branches = context.getNodeData().get(ConditionNodeConstants.FIELD_BRANCH);
    if (branches instanceof List) {
      for (Object branch : (List<?>) branches) {
        if (!(branch instanceof Map)) {
          continue;
        }
        Map<?, ?> branchMap = (Map<?, ?>) branch;
        if (matchesBranch(context, branchMap)) {
          Object key = branchMap.get(ConditionNodeConstants.FIELD_KEY);
          return key == null ? String.valueOf(branchMap.get(ConditionNodeConstants.FIELD_NAME)) : String.valueOf(key);
        }
      }
      return ConditionNodeConstants.PORT_ELSE;
    }
    Object conditions = context.getNodeData().get(ConditionNodeConstants.FIELD_CONDITIONS);
    if (conditions instanceof List) {
      for (Object condition : (List<?>) conditions) {
        if (condition instanceof Map && evaluateCondition(context, ((Map<?, ?>) condition).get("value"))) {
          Object key = ((Map<?, ?>) condition).get(ConditionNodeConstants.FIELD_KEY);
          return key == null ? RuntimeConstants.PORT_TRUE : String.valueOf(key);
        }
      }
      return ConditionNodeConstants.PORT_ELSE;
    }
    String expression = String.valueOf(context.getNodeData().get(RuntimeConstants.DATA_EXPRESSION));
    Object value = service(context).evaluate(expression, new ExpressionContext(context.getInputs(), context.getState()));
    return Boolean.TRUE.equals(value) ? RuntimeConstants.PORT_TRUE : RuntimeConstants.PORT_FALSE;
  }

  private boolean matchesBranch(ExecutionContext context, Map<?, ?> branch) {
    Object rawConditions = branch.get(ConditionNodeConstants.FIELD_CONDITIONS);
    if (!(rawConditions instanceof List) || ((List<?>) rawConditions).isEmpty()) {
      return false;
    }
    boolean and = !ConditionNodeConstants.LOGIC_OR.equalsIgnoreCase(
        String.valueOf(branch.get(ConditionNodeConstants.FIELD_LOGIC)));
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
    if (ConditionNodeConstants.FIELD_EXPRESSION.equals(value.get(ConditionNodeConstants.FIELD_TYPE))) {
      Object expression = value.get(ConditionNodeConstants.FIELD_CONTENT);
      Object result = service(context).evaluate(expression == null ? "" : String.valueOf(expression),
          new ExpressionContext(context.getInputs(), context.getState()));
      return Boolean.TRUE.equals(result);
    }
    Object left = FlowGramNodeDataAdapter.resolveFlowValue(value.get(ConditionNodeConstants.FIELD_LEFT),
        context.getInputs(), context.getState(), service(context));
    Object right = FlowGramNodeDataAdapter.resolveFlowValue(value.get(ConditionNodeConstants.FIELD_RIGHT),
        context.getInputs(), context.getState(), service(context));
    String operator = String.valueOf(value.get(ConditionNodeConstants.FIELD_OPERATOR));
    return compare(left, operator, right);
  }

  private boolean compare(Object left, String operator, Object right) {
    switch (operator) {
      case ConditionNodeConstants.OPERATOR_EQ:
        return left == null ? right == null : left.equals(right);
      case ConditionNodeConstants.OPERATOR_NEQ:
        return !(left == null ? right == null : left.equals(right));
      case ConditionNodeConstants.OPERATOR_GT:
      case ConditionNodeConstants.OPERATOR_GTE:
      case ConditionNodeConstants.OPERATOR_LT:
      case ConditionNodeConstants.OPERATOR_LTE:
        return compareNumbers(left, operator, right);
      case ConditionNodeConstants.OPERATOR_CONTAINS:
      case ConditionNodeConstants.OPERATOR_NOT_CONTAINS:
        return compareContains(left, operator, right);
      case ConditionNodeConstants.OPERATOR_IN:
      case ConditionNodeConstants.OPERATOR_NOT_IN:
        return compareIn(left, operator, right);
      case ConditionNodeConstants.OPERATOR_IS_EMPTY:
        return isEmpty(left);
      case ConditionNodeConstants.OPERATOR_IS_NOT_EMPTY:
        return !isEmpty(left);
      case ConditionNodeConstants.OPERATOR_IS_TRUE:
        return Boolean.TRUE.equals(left);
      case ConditionNodeConstants.OPERATOR_IS_FALSE:
        return Boolean.FALSE.equals(left);
      default:
        return false;
    }
  }

  private boolean compareNumbers(Object left, String operator, Object right) {
    int compared = Double.compare(number(left), number(right));
    return (ConditionNodeConstants.OPERATOR_GT.equals(operator) && compared > 0)
        || (ConditionNodeConstants.OPERATOR_GTE.equals(operator) && compared >= 0)
        || (ConditionNodeConstants.OPERATOR_LT.equals(operator) && compared < 0)
        || (ConditionNodeConstants.OPERATOR_LTE.equals(operator) && compared <= 0);
  }

  private boolean compareContains(Object left, String operator, Object right) {
    boolean contains = left instanceof Iterable
        ? iterableContains((Iterable<?>) left, right)
        : left != null && right != null && String.valueOf(left).contains(String.valueOf(right));
    return ConditionNodeConstants.OPERATOR_CONTAINS.equals(operator) ? contains : !contains;
  }

  private boolean compareIn(Object left, String operator, Object right) {
    boolean in = right instanceof Iterable
        ? iterableContains((Iterable<?>) right, left)
        : right != null && left != null && String.valueOf(right).contains(String.valueOf(left));
    return ConditionNodeConstants.OPERATOR_IN.equals(operator) ? in : !in;
  }

  private boolean isEmpty(Object left) {
    return left == null || "".equals(left) || (left instanceof Map && ((Map<?, ?>) left).isEmpty())
        || (left instanceof Iterable && !((Iterable<?>) left).iterator().hasNext());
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
