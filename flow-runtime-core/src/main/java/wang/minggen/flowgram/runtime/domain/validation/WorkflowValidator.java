package wang.minggen.flowgram.runtime.domain.validation;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class WorkflowValidator {

  public ValidationResult validate(WorkflowSchema schema) {
    List<String> errors = new ArrayList<String>();
    Set<String> nodeIDs = new HashSet<String>();
    boolean hasStart = false;
    boolean hasEnd = false;

    if (schema == null || schema.getNodes() == null) {
      errors.add("Workflow schema must have nodes");
      return ValidationResult.invalid(errors);
    }

    for (WorkflowNodeSchema node : schema.getNodes()) {
      nodeIDs.add(node.getId());
      if (RuntimeConstants.NODE_START.equals(node.getType())) {
        hasStart = true;
      }
      if (RuntimeConstants.NODE_END.equals(node.getType())) {
        hasEnd = true;
      }
    }

    if (!hasStart) {
      errors.add("Workflow schema must have a start node");
    }
    if (!hasEnd) {
      errors.add("Workflow schema must have an end node");
    }

    if (schema.getEdges() != null) {
      for (WorkflowEdgeSchema edge : schema.getEdges()) {
        if (!nodeIDs.contains(edge.getSourceNodeID())) {
          errors.add("Edge source node not found: " + edge.getSourceNodeID());
        }
        if (!nodeIDs.contains(edge.getTargetNodeID())) {
          errors.add("Edge target node not found: " + edge.getTargetNodeID());
        }
      }
    }

    return errors.isEmpty() ? ValidationResult.valid() : ValidationResult.invalid(errors);
  }
}
