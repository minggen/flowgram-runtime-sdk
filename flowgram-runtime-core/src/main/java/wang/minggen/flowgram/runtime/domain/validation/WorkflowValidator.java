package wang.minggen.flowgram.runtime.domain.validation;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class WorkflowValidator {

  public ValidationResult validate(WorkflowSchema schema) {
    List<String> errors = new ArrayList<String>();
    Set<String> nodeIDs = new HashSet<String>();
    Map<String, WorkflowNodeSchema> nodesByID = new LinkedHashMap<String, WorkflowNodeSchema>();
    boolean hasStart = false;
    int startCount = 0;
    boolean hasEnd = false;

    if (schema == null || schema.getNodes() == null) {
      errors.add("Workflow schema must have nodes");
      return ValidationResult.invalid(errors);
    }

    for (WorkflowNodeSchema node : schema.getNodes()) {
      if (node == null) {
        errors.add("Workflow node must not be null");
        continue;
      }
      if (isBlank(node.getId())) {
        errors.add("Workflow node id must not be blank");
      } else if (!nodeIDs.add(node.getId())) {
        errors.add("Duplicate workflow node id: " + node.getId());
      } else {
        nodesByID.put(node.getId(), node);
      }
      if (isBlank(node.getType())) {
        errors.add("Workflow node type must not be blank: " + node.getId());
      }
      if (RuntimeConstants.NODE_START.equals(node.getType())) {
        hasStart = true;
        startCount++;
      }
      if (RuntimeConstants.NODE_END.equals(node.getType())) {
        hasEnd = true;
      }
    }

    if (!hasStart) {
      errors.add("Workflow schema must have a start node");
    } else if (startCount != 1) {
      errors.add("Workflow schema must have exactly one start node");
    }
    if (!hasEnd) {
      errors.add("Workflow schema must have an end node");
    }

    if (schema.getEdges() != null) {
      for (WorkflowEdgeSchema edge : schema.getEdges()) {
        if (edge == null) {
          errors.add("Workflow edge must not be null");
          continue;
        }
        if (!nodeIDs.contains(edge.getSourceNodeID())) {
          errors.add("Edge source node not found: " + edge.getSourceNodeID());
        }
        if (!nodeIDs.contains(edge.getTargetNodeID())) {
          errors.add("Edge target node not found: " + edge.getTargetNodeID());
        }
        validateConditionPort(edge, nodesByID, errors);
      }
    }

    return errors.isEmpty() ? ValidationResult.valid() : ValidationResult.invalid(errors);
  }

  private void validateConditionPort(WorkflowEdgeSchema edge, Map<String, WorkflowNodeSchema> nodesByID,
                                     List<String> errors) {
    if (isBlank(edge.getSourcePortID())) {
      return;
    }
    WorkflowNodeSchema source = nodesByID.get(edge.getSourceNodeID());
    if (source == null || !RuntimeConstants.NODE_CONDITION.equals(source.getType())) {
      return;
    }
    if (!conditionPorts(source).contains(edge.getSourcePortID())) {
      errors.add("Condition edge sourcePortID not found: " + source.getId() + "/" + edge.getSourcePortID());
    }
  }

  private Set<String> conditionPorts(WorkflowNodeSchema node) {
    Set<String> ports = new HashSet<String>();
    Map<String, Object> data = node.getData();
    Object branches = data == null ? null : data.get("branch");
    if (branches instanceof List) {
      for (Object branch : (List<?>) branches) {
        if (branch instanceof Map) {
          Object key = ((Map<?, ?>) branch).get("key");
          ports.add(key == null ? String.valueOf(((Map<?, ?>) branch).get("name")) : String.valueOf(key));
        }
      }
      ports.add("else");
      return ports;
    }
    Object conditions = data == null ? null : data.get("conditions");
    if (conditions instanceof List) {
      for (Object condition : (List<?>) conditions) {
        if (condition instanceof Map) {
          Object key = ((Map<?, ?>) condition).get("key");
          if (key != null) {
            ports.add(String.valueOf(key));
          }
        }
      }
      ports.add("else");
    }
    ports.add(RuntimeConstants.PORT_TRUE);
    ports.add(RuntimeConstants.PORT_FALSE);
    return ports;
  }

  private boolean isBlank(String value) {
    return value == null || value.trim().length() == 0;
  }
}
