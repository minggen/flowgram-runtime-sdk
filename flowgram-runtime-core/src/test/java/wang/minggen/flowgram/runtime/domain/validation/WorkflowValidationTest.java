package wang.minggen.flowgram.runtime.domain.validation;

import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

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

  @Test
  void rejectsBlankAndDuplicateNodeIdsAndMultipleStartNodes() {
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(
        node("start_0", "start"),
        node("start_1", "start"),
        node("task_0", "llm"),
        node("task_0", "http"),
        node("", "end")
    ));

    ValidationResult result = new WorkflowValidator().validate(schema);

    assertThat(result.isValid()).isFalse();
    assertThat(result.getErrors()).contains(
        "Workflow schema must have exactly one start node",
        "Workflow node id must not be blank",
        "Duplicate workflow node id: task_0"
    );
  }

  @Test
  void rejectsConditionEdgesWithoutMatchingBranchPort() {
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(
        node("start_0", "start"),
        node("condition_0", "condition", conditionData()),
        node("end_0", "end")
    ));
    schema.setEdges(Arrays.asList(
        edge("start_0", "condition_0", null),
        edge("condition_0", "end_0", "missing")
    ));

    ValidationResult result = new WorkflowValidator().validate(schema);

    assertThat(result.isValid()).isFalse();
    assertThat(result.getErrors()).contains("Condition edge sourcePortID not found: condition_0/missing");
  }

  private WorkflowNodeSchema node(String id, String type) {
    return node(id, type, null);
  }

  private WorkflowNodeSchema node(String id, String type, Map<String, Object> data) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    node.setData(data);
    return node;
  }

  private WorkflowEdgeSchema edge(String source, String target, String sourcePortID) {
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID(source);
    edge.setTargetNodeID(target);
    edge.setSourcePortID(sourcePortID);
    return edge;
  }

  private Map<String, Object> conditionData() {
    Map<String, Object> branch = new LinkedHashMap<String, Object>();
    branch.put("key", "matched");
    branch.put("conditions", Arrays.asList(new LinkedHashMap<String, Object>()));
    Map<String, Object> data = new LinkedHashMap<String, Object>();
    data.put("branch", Arrays.asList(branch));
    return data;
  }
}
