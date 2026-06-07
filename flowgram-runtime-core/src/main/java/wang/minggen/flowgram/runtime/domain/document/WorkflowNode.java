package wang.minggen.flowgram.runtime.domain.document;

import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
public class WorkflowNode {
  private final String id;
  private final String type;
  private final Map<String, Object> data;
  private final List<WorkflowNodeSchema> blocks;
  private final List<WorkflowEdgeSchema> edges;
  private final List<WorkflowNode> prev = new ArrayList<WorkflowNode>();
  private final List<WorkflowNode> next = new ArrayList<WorkflowNode>();
  private final List<WorkflowNode> defaultNext = new ArrayList<WorkflowNode>();
  private final Map<String, WorkflowNode> nextBySourcePortID = new LinkedHashMap<String, WorkflowNode>();

  WorkflowNode(WorkflowNodeSchema schema) {
    this.id = schema.getId();
    this.type = schema.getType();
    this.data = schema.getData() == null ? new LinkedHashMap<String, Object>() : schema.getData();
    this.blocks = schema.getBlocks() == null
        ? Collections.<WorkflowNodeSchema>emptyList()
        : schema.getBlocks();
    this.edges = schema.getEdges() == null
        ? Collections.<WorkflowEdgeSchema>emptyList()
        : schema.getEdges();
  }

  void addPrev(WorkflowNode node) {
    this.prev.add(node);
  }

  void addNext(WorkflowNode node, String sourcePortID) {
    this.next.add(node);
    if (sourcePortID == null) {
      this.defaultNext.add(node);
    } else {
      this.nextBySourcePortID.put(sourcePortID, node);
    }
  }

  public List<WorkflowNode> getPrev() {
    return Collections.unmodifiableList(prev);
  }

  public List<WorkflowNode> getNext() {
    return Collections.unmodifiableList(next);
  }

  public List<WorkflowNode> getDefaultNext() {
    return Collections.unmodifiableList(defaultNext);
  }

  public WorkflowNode getNext(String sourcePortID) {
    return nextBySourcePortID.get(sourcePortID);
  }
}
