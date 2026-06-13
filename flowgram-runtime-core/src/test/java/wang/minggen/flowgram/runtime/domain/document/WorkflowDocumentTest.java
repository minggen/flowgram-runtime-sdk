package wang.minggen.flowgram.runtime.domain.document;

import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class WorkflowDocumentTest {

  @Test
  void buildsNodeLookupAndPrevNextRelationshipsFromEdges() {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowNodeSchema end = node("end_0", "end");
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID("start_0");
    edge.setTargetNodeID("end_0");

    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, end));
    schema.setEdges(Arrays.asList(edge));

    WorkflowDocument document = WorkflowDocument.from(schema);

    WorkflowNode startNode = document.getNode("start_0");
    WorkflowNode endNode = document.getNode("end_0");
    assertThat(document.getStart().getId()).isEqualTo("start_0");
    assertThat(document.getEnd().getId()).isEqualTo("end_0");
    assertThat(startNode.getNext()).containsExactly(endNode);
    assertThat(endNode.getPrev()).containsExactly(startNode);
  }

  private WorkflowNodeSchema node(String id, String type) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    return node;
  }
}
