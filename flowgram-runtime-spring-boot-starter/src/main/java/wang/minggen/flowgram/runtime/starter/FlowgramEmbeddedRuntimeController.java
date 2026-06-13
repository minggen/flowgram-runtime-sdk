package wang.minggen.flowgram.runtime.starter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import wang.minggen.flowgram.runtime.api.NodeRunInput;
import wang.minggen.flowgram.runtime.api.TaskReport;
import wang.minggen.flowgram.runtime.api.TaskRunInput;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.bridge.ComponentDefinition;
import wang.minggen.flowgram.runtime.bridge.FlowRuntimeBridge;
import wang.minggen.flowgram.runtime.domain.validation.ValidationResult;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Compatibility endpoints consumed by the bundled FlowGram editor runtime client.
 */
@RestController
@RequestMapping("${flowgram.api.base-path:/flowgram/api}/runtime")
public class FlowgramEmbeddedRuntimeController {
  private static final Set<String> EDITOR_ONLY_NODE_TYPES = new HashSet<String>();

  static {
    EDITOR_ONLY_NODE_TYPES.add("comment");
    EDITOR_ONLY_NODE_TYPES.add("group");
  }

  private final WorkflowRuntime runtime;
  private final FlowRuntimeBridge bridge;
  private final ObjectMapper objectMapper;

  public FlowgramEmbeddedRuntimeController(WorkflowRuntime runtime, FlowRuntimeBridge bridge, ObjectMapper objectMapper) {
    this.runtime = runtime;
    this.bridge = bridge;
    this.objectMapper = objectMapper;
  }

  @PostMapping("/validate")
  public ValidationResult validate(@RequestBody Map<String, Object> request) throws IOException {
    return runtime.validate(readExecutableSchema(request.get("schema")));
  }

  @PostMapping("/run")
  public Map<String, Object> run(@RequestBody Map<String, Object> request) throws IOException {
    String taskID = runtime.run(new TaskRunInput(readExecutableSchema(request.get("schema")),
        mapValue(request.get("inputs"))));
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put("taskID", taskID);
    return response;
  }

  @PostMapping("/node/run")
  public Map<String, Object> runNode(@RequestBody Map<String, Object> request) throws IOException {
    String taskID = runtime.runNode(new NodeRunInput(readExecutableSchema(request.get("schema")),
        String.valueOf(request.get("nodeID")), mapValue(request.get("inputs"))));
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put("taskID", taskID);
    return response;
  }

  @GetMapping("/result")
  public Map<String, Object> result(@RequestParam("taskID") String taskID) throws Exception {
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put("taskID", taskID);
    response.put("outputs", runtime.awaitResult(taskID, 5000L));
    return response;
  }

  @GetMapping("/report")
  public TaskReport report(@RequestParam("taskID") String taskID,
                           @RequestParam(value = "sinceVersion", defaultValue = "-1") long sinceVersion,
                           @RequestParam(value = "sinceSequence", defaultValue = "-1") long sinceSequence) {
    return runtime.report(taskID, sinceVersion, sinceSequence);
  }

  @PostMapping("/cancel")
  public Map<String, Object> cancel(@RequestBody Map<String, Object> request) {
    String taskID = String.valueOf(request.get("taskID"));
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put("taskID", taskID);
    response.put("cancelled", runtime.cancel(taskID));
    return response;
  }

  @GetMapping("/components")
  public List<ComponentDefinition> components(@RequestParam(value = "category", required = false) String category,
                                              @RequestParam(value = "bizType", required = false) String bizType) {
    return bridge.listComponents(category, bizType);
  }

  private WorkflowSchema readExecutableSchema(Object schema) throws IOException {
    WorkflowSchema parsed;
    if (schema instanceof String) {
      parsed = objectMapper.readValue(String.valueOf(schema), WorkflowSchema.class);
    } else {
      parsed = objectMapper.convertValue(schema, WorkflowSchema.class);
    }
    return executableSchema(parsed);
  }

  private WorkflowSchema executableSchema(WorkflowSchema schema) {
    if (schema == null || schema.getNodes() == null) {
      return schema;
    }
    Set<String> executableNodeIds = new HashSet<String>();
    List<WorkflowNodeSchema> executableNodes = new ArrayList<WorkflowNodeSchema>();
    for (WorkflowNodeSchema node : schema.getNodes()) {
      if (node != null && !EDITOR_ONLY_NODE_TYPES.contains(node.getType())) {
        executableNodes.add(node);
        executableNodeIds.add(node.getId());
      }
    }
    List<WorkflowEdgeSchema> executableEdges = new ArrayList<WorkflowEdgeSchema>();
    if (schema.getEdges() != null) {
      for (WorkflowEdgeSchema edge : schema.getEdges()) {
        if (edge != null
            && executableNodeIds.contains(edge.getSourceNodeID())
            && executableNodeIds.contains(edge.getTargetNodeID())) {
          executableEdges.add(edge);
        }
      }
    }
    schema.setNodes(executableNodes);
    schema.setEdges(executableEdges);
    schema.setGroups(new ArrayList<wang.minggen.flowgram.runtime.schema.WorkflowGroupSchema>());
    return schema;
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> mapValue(Object value) {
    if (value == null) {
      return new LinkedHashMap<String, Object>();
    }
    return objectMapper.convertValue(value, Map.class);
  }
}
