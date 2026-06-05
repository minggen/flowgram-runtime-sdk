package wang.minggen.flowgram.runtime.node;

import wang.minggen.flowgram.runtime.api.TaskRunInput;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BuiltinControlNodeExecutorTest {

  @Test
  void assignNodeWritesConfiguredValuesIntoOutputs() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder().build();
    try {
      Map<String, Object> assignments = new LinkedHashMap<String, Object>();
      assignments.put("greeting", "Hello {{input.name}}");
      assignments.put("score", 7);
      Map<String, Object> data = new LinkedHashMap<String, Object>();
      data.put("assignments", assignments);

      Map<String, Object> inputs = new LinkedHashMap<String, Object>();
      inputs.put("name", "Ada");

      String taskID = runtime.run(new TaskRunInput(schema(node("assign_0", "assign", data)), inputs));
      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(outputs).containsEntry("name", "Ada");
      assertThat(outputs).containsEntry("greeting", "Hello Ada");
      assertThat(outputs).containsEntry("score", 7);
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void conditionNodeRoutesByBooleanExpression() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder().build();
    try {
      Map<String, Object> conditionData = new LinkedHashMap<String, Object>();
      conditionData.put("expression", "score >= 60");

      Map<String, Object> passedAssignments = new LinkedHashMap<String, Object>();
      passedAssignments.put("status", "passed");
      Map<String, Object> passedData = new LinkedHashMap<String, Object>();
      passedData.put("assignments", passedAssignments);

      Map<String, Object> failedAssignments = new LinkedHashMap<String, Object>();
      failedAssignments.put("status", "failed");
      Map<String, Object> failedData = new LinkedHashMap<String, Object>();
      failedData.put("assignments", failedAssignments);

      WorkflowNodeSchema start = node("start_0", "start", null);
      WorkflowNodeSchema condition = node("condition_0", "condition", conditionData);
      WorkflowNodeSchema passed = node("assign_passed", "assign", passedData);
      WorkflowNodeSchema failed = node("assign_failed", "assign", failedData);
      WorkflowNodeSchema end = node("end_0", "end", null);
      WorkflowSchema schema = new WorkflowSchema();
      schema.setNodes(Arrays.asList(start, condition, passed, failed, end));
      schema.setEdges(Arrays.asList(
          edge("start_0", "condition_0"),
          edge("condition_0", "assign_failed", "false"),
          edge("condition_0", "assign_passed", "true"),
          edge("assign_passed", "end_0"),
          edge("assign_failed", "end_0")
      ));

      Map<String, Object> inputs = new LinkedHashMap<String, Object>();
      inputs.put("score", 80);

      String taskID = runtime.run(new TaskRunInput(schema, inputs));
      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(outputs).containsEntry("status", "passed");
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void assignNodeWritesNestedOutputPaths() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder().build();
    try {
      Map<String, Object> assignments = new LinkedHashMap<String, Object>();
      assignments.put("user.name", "{{input.name}}");
      assignments.put("user.score", 98);
      Map<String, Object> data = new LinkedHashMap<String, Object>();
      data.put("assignments", assignments);

      Map<String, Object> inputs = new LinkedHashMap<String, Object>();
      inputs.put("name", "Ada");

      String taskID = runtime.run(new TaskRunInput(schema(node("assign_0", "assign", data)), inputs));
      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(outputs).containsKey("user");
      @SuppressWarnings("unchecked")
      Map<String, Object> user = (Map<String, Object>) outputs.get("user");
      assertThat(user)
          .containsEntry("name", "Ada")
          .containsEntry("score", 98);
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void conditionNodeCanReadPreviousNodeOutputs() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder().build();
    try {
      Map<String, Object> scoreAssignments = new LinkedHashMap<String, Object>();
      scoreAssignments.put("score", 80);
      Map<String, Object> scoreData = new LinkedHashMap<String, Object>();
      scoreData.put("assignments", scoreAssignments);

      Map<String, Object> conditionData = new LinkedHashMap<String, Object>();
      conditionData.put("expression", "assign_score.score >= 60");

      Map<String, Object> passedAssignments = new LinkedHashMap<String, Object>();
      passedAssignments.put("status", "passed");
      Map<String, Object> passedData = new LinkedHashMap<String, Object>();
      passedData.put("assignments", passedAssignments);

      Map<String, Object> failedAssignments = new LinkedHashMap<String, Object>();
      failedAssignments.put("status", "failed");
      Map<String, Object> failedData = new LinkedHashMap<String, Object>();
      failedData.put("assignments", failedAssignments);

      WorkflowSchema schema = new WorkflowSchema();
      schema.setNodes(Arrays.asList(
          node("start_0", "start", null),
          node("assign_score", "assign", scoreData),
          node("condition_0", "condition", conditionData),
          node("assign_passed", "assign", passedData),
          node("assign_failed", "assign", failedData),
          node("end_0", "end", null)
      ));
      schema.setEdges(Arrays.asList(
          edge("start_0", "assign_score"),
          edge("assign_score", "condition_0"),
          edge("condition_0", "assign_failed", "false"),
          edge("condition_0", "assign_passed", "true"),
          edge("assign_passed", "end_0"),
          edge("assign_failed", "end_0")
      ));

      String taskID = runtime.run(new TaskRunInput(schema, new LinkedHashMap<String, Object>()));
      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(outputs).containsEntry("status", "passed");
    } finally {
      runtime.shutdown();
    }
  }

  private WorkflowSchema schema(WorkflowNodeSchema middle) {
    WorkflowNodeSchema start = node("start_0", "start", null);
    WorkflowNodeSchema end = node("end_0", "end", null);
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, middle, end));
    schema.setEdges(Arrays.asList(edge("start_0", middle.getId()), edge(middle.getId(), "end_0")));
    return schema;
  }

  private WorkflowEdgeSchema edge(String source, String target) {
    return edge(source, target, null);
  }

  private WorkflowEdgeSchema edge(String source, String target, String sourcePortID) {
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID(source);
    edge.setTargetNodeID(target);
    edge.setSourcePortID(sourcePortID);
    return edge;
  }

  private WorkflowNodeSchema node(String id, String type, Map<String, Object> data) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    node.setData(data);
    return node;
  }
}
