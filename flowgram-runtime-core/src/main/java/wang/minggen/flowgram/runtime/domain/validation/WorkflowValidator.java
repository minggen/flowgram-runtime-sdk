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

/**
 * 工作流校验模型的核心类型。
 */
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
        if (!isBlank(edge.getSourceNodeID()) && edge.getSourceNodeID().equals(edge.getTargetNodeID())) {
          errors.add("Workflow edge must not be self-loop: " + edge.getSourceNodeID());
        }
        validateConditionPort(edge, nodesByID, errors);
      }
    }
    validateDag(schema, nodesByID, errors);

    return errors.isEmpty() ? ValidationResult.valid() : ValidationResult.invalid(errors);
  }

  private void validateDag(WorkflowSchema schema, Map<String, WorkflowNodeSchema> nodesByID, List<String> errors) {
    if (nodesByID.isEmpty()) {
      return;
    }
    Map<String, List<String>> next = adjacency(schema, nodesByID, false);
    detectCycles(next, errors);
    WorkflowNodeSchema start = singleNodeOfType(nodesByID, RuntimeConstants.NODE_START);
    if (start == null) {
      return;
    }
    Set<String> reachable = new HashSet<String>();
    collectReachable(start.getId(), next, reachable);
    for (String nodeID : nodesByID.keySet()) {
      if (!reachable.contains(nodeID)) {
        errors.add("Workflow node is unreachable from start: " + nodeID);
      }
    }
    Map<String, List<String>> previous = adjacency(schema, nodesByID, true);
    Set<String> canReachEnd = new HashSet<String>();
    for (WorkflowNodeSchema node : nodesByID.values()) {
      if (RuntimeConstants.NODE_END.equals(node.getType())) {
        collectReachable(node.getId(), previous, canReachEnd);
      }
    }
    for (String nodeID : nodesByID.keySet()) {
      WorkflowNodeSchema node = nodesByID.get(nodeID);
      if (!RuntimeConstants.NODE_END.equals(node.getType())
          && reachable.contains(nodeID)
          && !canReachEnd.contains(nodeID)) {
        errors.add("Workflow node cannot reach an end node: " + nodeID);
      }
    }
  }

  private Map<String, List<String>> adjacency(WorkflowSchema schema, Map<String, WorkflowNodeSchema> nodesByID,
                                              boolean reverse) {
    Map<String, List<String>> result = new LinkedHashMap<String, List<String>>();
    for (String nodeID : nodesByID.keySet()) {
      result.put(nodeID, new ArrayList<String>());
    }
    if (schema.getEdges() == null) {
      return result;
    }
    for (WorkflowEdgeSchema edge : schema.getEdges()) {
      if (edge == null
          || !nodesByID.containsKey(edge.getSourceNodeID())
          || !nodesByID.containsKey(edge.getTargetNodeID())) {
        continue;
      }
      String source = reverse ? edge.getTargetNodeID() : edge.getSourceNodeID();
      String target = reverse ? edge.getSourceNodeID() : edge.getTargetNodeID();
      result.get(source).add(target);
    }
    return result;
  }

  private void detectCycles(Map<String, List<String>> next, List<String> errors) {
    Set<String> visiting = new HashSet<String>();
    Set<String> visited = new HashSet<String>();
    List<String> path = new ArrayList<String>();
    for (String nodeID : next.keySet()) {
      if (!visited.contains(nodeID)) {
        detectCycles(nodeID, next, visiting, visited, path, errors);
      }
    }
  }

  private void detectCycles(String nodeID, Map<String, List<String>> next, Set<String> visiting,
                            Set<String> visited, List<String> path, List<String> errors) {
    visiting.add(nodeID);
    path.add(nodeID);
    for (String target : next.get(nodeID)) {
      if (visiting.contains(target)) {
        errors.add("Workflow schema must not contain cycles: " + cyclePath(path, target));
      } else if (!visited.contains(target)) {
        detectCycles(target, next, visiting, visited, path, errors);
      }
    }
    path.remove(path.size() - 1);
    visiting.remove(nodeID);
    visited.add(nodeID);
  }

  private String cyclePath(List<String> path, String repeatedNodeID) {
    int startIndex = path.indexOf(repeatedNodeID);
    List<String> cycle = new ArrayList<String>();
    for (int index = Math.max(0, startIndex); index < path.size(); index++) {
      cycle.add(path.get(index));
    }
    cycle.add(repeatedNodeID);
    StringBuilder builder = new StringBuilder();
    for (int index = 0; index < cycle.size(); index++) {
      if (index > 0) {
        builder.append(" -> ");
      }
      builder.append(cycle.get(index));
    }
    return builder.toString();
  }

  private void collectReachable(String nodeID, Map<String, List<String>> next, Set<String> reachable) {
    if (!reachable.add(nodeID)) {
      return;
    }
    List<String> targets = next.get(nodeID);
    if (targets == null) {
      return;
    }
    for (String target : targets) {
      collectReachable(target, next, reachable);
    }
  }

  private WorkflowNodeSchema singleNodeOfType(Map<String, WorkflowNodeSchema> nodesByID, String type) {
    WorkflowNodeSchema found = null;
    for (WorkflowNodeSchema node : nodesByID.values()) {
      if (type.equals(node.getType())) {
        if (found != null) {
          return null;
        }
        found = node;
      }
    }
    return found;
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
