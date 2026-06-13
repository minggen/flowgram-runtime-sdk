package wang.minggen.flowgram.runtime.expression;

import wang.minggen.flowgram.runtime.domain.state.WorkflowState;
import lombok.Value;

import java.util.Collections;
import java.util.Map;

/**
 * 表达式执行上下文的核心类型。
 */
@Value
public class ExpressionContext {
  Map<String, Object> inputs;
  WorkflowState state;

  /**
   * 表达式求值时输入变量默认为空 Map，使脚本上下文保持可遍历。
   */
  public Map<String, Object> getInputs() {
    return inputs == null ? Collections.<String, Object>emptyMap() : inputs;
  }
}
