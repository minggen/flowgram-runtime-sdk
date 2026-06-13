package wang.minggen.flowgram.runtime.schema;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class WorkflowSchemaDeserializeTest {

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void deserializesWorkflowSchemaAndAliasesLegacyPortFields() throws Exception {
    String json = "{"
        + "\"nodes\":["
        + "{\"id\":\"start_0\",\"type\":\"start\",\"meta\":{\"position\":{\"x\":1,\"y\":2}},"
        + "\"data\":{\"title\":\"Start\",\"outputs\":{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\"}}}}},"
        + "{\"id\":\"end_0\",\"type\":\"end\",\"meta\":{\"position\":{\"x\":3,\"y\":4}},"
        + "\"data\":{\"title\":\"End\",\"inputsValues\":{\"name\":{\"type\":\"ref\",\"content\":[\"start_0\",\"name\"]}}}}"
        + "],"
        + "\"edges\":[{\"sourceNodeID\":\"start_0\",\"targetNodeID\":\"end_0\",\"sourcePort\":\"out\",\"targetPort\":\"in\"}],"
        + "\"globalVariable\":{\"type\":\"object\",\"properties\":{\"tenant\":{\"type\":\"string\",\"default\":\"demo\"}}}"
        + "}";

    WorkflowSchema schema = objectMapper.readValue(json, WorkflowSchema.class);

    assertThat(schema.getNodes()).hasSize(2);
    assertThat(schema.getNodes().get(0).getId()).isEqualTo("start_0");
    assertThat(schema.getNodes().get(0).getMeta().getPosition().getX()).isEqualTo(1);
    assertThat(schema.getNodes().get(0).getData().get("outputs")).isInstanceOf(JsonSchema.class);
    assertThat(schema.getEdges()).hasSize(1);
    assertThat(schema.getEdges().get(0).getSourcePortID()).isEqualTo("out");
    assertThat(schema.getEdges().get(0).getTargetPortID()).isEqualTo("in");
    assertThat(schema.getGlobalVariable().getProperties()).containsKey("tenant");
  }
}
