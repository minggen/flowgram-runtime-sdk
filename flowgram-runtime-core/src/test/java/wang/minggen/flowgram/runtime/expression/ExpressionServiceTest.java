package wang.minggen.flowgram.runtime.expression;

import wang.minggen.flowgram.runtime.domain.state.WorkflowState;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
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

  @Test
  void rejectsDangerousScriptBeforeExecution() {
    ExpressionService service = new ExpressionService(8, ScriptExecutionOptions.builder()
        .timeoutMs(1000L)
        .build());

    assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
      @Override
      public void call() {
        service.evaluate("import java.lang.System; return System.getenv();", new ExpressionContext(null, null));
      }
    }).hasMessageContaining("Script contains forbidden token");
  }

  @Test
  void stopsScriptWhenExecutionTimeoutIsExceeded() {
    ExpressionService service = new ExpressionService(8, ScriptExecutionOptions.builder()
        .timeoutMs(50L)
        .build());

    assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
      @Override
      public void call() {
        service.evaluate("while (true) {}", new ExpressionContext(null, null));
      }
    }).hasMessageContaining("Script execution timed out");
  }
}
