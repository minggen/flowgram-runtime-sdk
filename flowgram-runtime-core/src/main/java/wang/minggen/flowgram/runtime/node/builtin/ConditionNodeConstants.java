package wang.minggen.flowgram.runtime.node.builtin;

/**
 * 内置节点执行器的核心类型。
 */
final class ConditionNodeConstants {
  static final String FIELD_BRANCH = "branch";
  static final String FIELD_CONDITIONS = "conditions";
  static final String FIELD_KEY = "key";
  static final String FIELD_NAME = "name";
  static final String FIELD_LOGIC = "logic";
  static final String FIELD_TYPE = "type";
  static final String FIELD_CONTENT = "content";
  static final String FIELD_LEFT = "left";
  static final String FIELD_RIGHT = "right";
  static final String FIELD_OPERATOR = "operator";
  static final String FIELD_EXPRESSION = "expression";
  static final String PORT_ELSE = "else";

  static final String LOGIC_AND = "and";
  static final String LOGIC_OR = "or";

  static final String OPERATOR_EQ = "eq";
  static final String OPERATOR_NEQ = "neq";
  static final String OPERATOR_GT = "gt";
  static final String OPERATOR_GTE = "gte";
  static final String OPERATOR_LT = "lt";
  static final String OPERATOR_LTE = "lte";
  static final String OPERATOR_CONTAINS = "contains";
  static final String OPERATOR_NOT_CONTAINS = "not_contains";
  static final String OPERATOR_IN = "in";
  static final String OPERATOR_NOT_IN = "nin";
  static final String OPERATOR_IS_EMPTY = "is_empty";
  static final String OPERATOR_IS_NOT_EMPTY = "is_not_empty";
  static final String OPERATOR_IS_TRUE = "is_true";
  static final String OPERATOR_IS_FALSE = "is_false";

  private ConditionNodeConstants() {
  }
}
