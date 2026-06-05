package wang.minggen.flowgram.runtime.domain.validation;

import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class WorkflowValidationTest {

  @Test
  void rejectsMissingEndNodeAndUnknownEdgeEndpoint() {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID("start_0");
    edge.setTargetNodeID("missing");
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start));
    schema.setEdges(Arrays.asList(edge));

    ValidationResult result = new WorkflowValidator().validate(schema);

    assertThat(result.isValid()).isFalse();
    assertThat(result.getErrors()).contains("Workflow schema must have an end node");
    assertThat(result.getErrors()).contains("Edge target node not found: missing");
  }

  private WorkflowNodeSchema node(String id, String type) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    return node;
  }
}
