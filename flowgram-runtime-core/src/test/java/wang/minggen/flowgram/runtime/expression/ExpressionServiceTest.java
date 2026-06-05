package wang.minggen.flowgram.runtime.expression;

import wang.minggen.flowgram.runtime.domain.state.WorkflowState;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ExpressionServiceTest {

  @Test
  void cachesCompiledScriptsByExpression() {
    ExpressionService service = new ExpressionService(8);
    Map<String, Object> inputs = new LinkedHashMap<String, Object>();
    inputs.put("score", 80);
    ExpressionContext context = new ExpressionContext(inputs, new WorkflowState());

    assertThat(service.evaluate("score >= 60", context)).isEqualTo(Boolean.TRUE);
    assertThat(service.evaluate("score >= 60", context)).isEqualTo(Boolean.TRUE);

    assertThat(service.cachedScriptCount()).isEqualTo(1);
  }
}
