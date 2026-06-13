package wang.minggen.flowgram.runtime.domain.state;

import wang.minggen.flowgram.runtime.schema.JsonSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class WorkflowStateTest {

  @Test
  void resolvesGlobalDefaultsRefsAndTemplates() {
    WorkflowSchema schema = new WorkflowSchema();
    JsonSchema global = objectSchema();
    JsonSchema tenant = new JsonSchema();
    tenant.setType("string");
    tenant.setDefaultValue("demo");
    global.getProperties().put("tenant", tenant);
    schema.setGlobalVariable(global);

    WorkflowState state = new WorkflowState();
    state.init(schema);
    state.setVariable("start_0", "name", "Ada", "string", null);

    assertThat(state.resolveRef(Arrays.asList("global", "tenant")).getValue()).isEqualTo("demo");
    assertThat(state.resolveRef(Arrays.asList("start_0", "name")).getValue()).isEqualTo("Ada");
    assertThat(state.resolveTemplate("hello {{start_0.name}} from {{global.tenant}}")).isEqualTo("hello Ada from demo");
  }

  private JsonSchema objectSchema() {
    JsonSchema schema = new JsonSchema();
    schema.setType("object");
    schema.setProperties(new LinkedHashMap<String, JsonSchema>());
    return schema;
  }
}
