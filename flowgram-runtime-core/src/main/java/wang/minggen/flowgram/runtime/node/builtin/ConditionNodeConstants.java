package wang.minggen.flowgram.runtime.node.builtin;

final class ConditionNodeConstants {
  static final String FIELD_BRANCH = "branch";
  static final String FIELD_EXPRESSION = "expression";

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
  static final String OPERATOR_IS_EMPTY = "is_empty";
  static final String OPERATOR_IS_NOT_EMPTY = "is_not_empty";

  private ConditionNodeConstants() {
  }
}
