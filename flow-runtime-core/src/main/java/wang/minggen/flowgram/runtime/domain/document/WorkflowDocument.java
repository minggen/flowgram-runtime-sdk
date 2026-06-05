package wang.minggen.flowgram.runtime.domain.document;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public class WorkflowDocument {
  private final Map<String, WorkflowNode> nodes;

  private WorkflowDocument(Map<String, WorkflowNode> nodes) {
    this.nodes = nodes;
  }

  public static WorkflowDocument from(WorkflowSchema schema) {
    Map<String, WorkflowNode> nodes = new LinkedHashMap<String, WorkflowNode>();
    for (WorkflowNodeSchema nodeSchema : schema.getNodes()) {
      nodes.put(nodeSchema.getId(), new WorkflowNode(nodeSchema));
    }
    for (WorkflowEdgeSchema edge : schema.getEdges()) {
      WorkflowNode source = nodes.get(edge.getSourceNodeID());
      WorkflowNode target = nodes.get(edge.getTargetNodeID());
      if (source != null && target != null) {
        source.addNext(target, edge.getSourcePortID());
        target.addPrev(source);
      }
    }
    return new WorkflowDocument(nodes);
  }

  public WorkflowNode getNode(String id) {
    return nodes.get(id);
  }

  public Collection<WorkflowNode> getNodes() {
    return nodes.values();
  }

  public WorkflowNode getStart() {
    return firstNodeOfType(RuntimeConstants.NODE_START);
  }

  public WorkflowNode getEnd() {
    return firstNodeOfType(RuntimeConstants.NODE_END);
  }

  private WorkflowNode firstNodeOfType(String type) {
    for (WorkflowNode node : nodes.values()) {
      if (type.equals(node.getType())) {
        return node;
      }
    }
    throw new IllegalStateException("Workflow node not found: " + type);
  }
}
