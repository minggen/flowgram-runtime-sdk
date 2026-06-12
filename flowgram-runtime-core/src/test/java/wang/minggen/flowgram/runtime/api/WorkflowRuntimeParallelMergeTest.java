package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.exception.FlowRuntimeException;
import wang.minggen.flowgram.runtime.domain.state.VariableValue;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkflowRuntimeParallelMergeTest {

  @Test
  void defaultParallelMergeStrategyFailsOnConflictingOutputs() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder().build();
    try {
      String taskID = runtime.run(new TaskRunInput(conflictingSchema(), new LinkedHashMap<String, Object>()));

      assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
        @Override
        public void call() throws Throwable {
          runtime.awaitResult(taskID, 1000L);
        }
      }).isInstanceOf(java.util.concurrent.ExecutionException.class)
          .hasCauseInstanceOf(FlowRuntimeException.class)
          .hasMessageContaining("PARALLEL_MERGE_CONFLICT")
          .hasMessageContaining("value");
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  @SuppressWarnings("unchecked")
  void collectAllParallelMergeStrategyKeepsEveryBranchOutput() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .parallelMergeStrategy(ParallelMergeStrategy.COLLECT_ALL)
        .build();
    try {
      Map<String, Object> inputs = new LinkedHashMap<String, Object>();
      inputs.put("seed", "root");
      String taskID = runtime.run(new TaskRunInput(conflictingSchema(), inputs));

      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(outputs).containsEntry("seed", "root");
      assertThat(outputs).doesNotContainKey("value");
      assertThat(outputs.get("parallelResults")).isInstanceOf(List.class);
      List<Map<String, Object>> parallelResults = (List<Map<String, Object>>) outputs.get("parallelResults");
      assertThat(parallelResults).hasSize(2);
      assertThat(parallelResults.get(0)).containsEntry("value", "A");
      assertThat(parallelResults.get(1)).containsEntry("value", "B");
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void lastWinsParallelMergeStrategyAllowsLaterBranchToOverwriteConflicts() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .parallelMergeStrategy(ParallelMergeStrategy.LAST_WINS)
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(conflictingSchema(), new LinkedHashMap<String, Object>()));

      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(outputs).containsEntry("value", "B");
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void parallelBranchesDoNotSeeEachOthersStateMutations() throws Exception {
    CountDownLatch stateWritten = new CountDownLatch(1);
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .registerExecutor(new StateWriterExecutor(stateWritten))
        .registerExecutor(new StateReaderExecutor(stateWritten))
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(stateIsolationSchema(), new LinkedHashMap<String, Object>()));

      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(outputs).containsEntry("writer", "done");
      assertThat(outputs).containsEntry("observed", "missing");
    } finally {
      runtime.shutdown();
    }
  }

  private WorkflowSchema conflictingSchema() {
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(
        node("start_0", "start", null),
        node("assign_a", "assign", singletonAssignments("value", "A")),
        node("assign_b", "assign", singletonAssignments("value", "B")),
        node("end_a", "end", null),
        node("end_b", "end", null)
    ));
    schema.setEdges(Arrays.asList(
        edge("start_0", "assign_a"),
        edge("start_0", "assign_b"),
        edge("assign_a", "end_a"),
        edge("assign_b", "end_b")
    ));
    return schema;
  }

  private WorkflowSchema stateIsolationSchema() {
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(
        node("start_0", "start", null),
        node("state_writer", "state-writer", null),
        node("state_reader", "state-reader", null),
        node("end_writer", "end", null),
        node("end_reader", "end", null)
    ));
    schema.setEdges(Arrays.asList(
        edge("start_0", "state_writer"),
        edge("start_0", "state_reader"),
        edge("state_writer", "end_writer"),
        edge("state_reader", "end_reader")
    ));
    return schema;
  }

  private Map<String, Object> singletonAssignments(String key, Object value) {
    Map<String, Object> assignments = new LinkedHashMap<String, Object>();
    assignments.put(key, value);
    Map<String, Object> data = new LinkedHashMap<String, Object>();
    data.put("assignments", assignments);
    return data;
  }

  private WorkflowEdgeSchema edge(String source, String target) {
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID(source);
    edge.setTargetNodeID(target);
    return edge;
  }

  private WorkflowNodeSchema node(String id, String type, Map<String, Object> data) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    node.setData(data == null ? new LinkedHashMap<String, Object>() : data);
    return node;
  }

  private static class StateWriterExecutor implements NodeExecutor {
    private final CountDownLatch stateWritten;

    StateWriterExecutor(CountDownLatch stateWritten) {
      this.stateWritten = stateWritten;
    }

    @Override
    public String type() {
      return "state-writer";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) {
      context.getState().setVariable(context.getNodeID(), "value", "dirty", null, null);
      stateWritten.countDown();
      Map<String, Object> outputs = new LinkedHashMap<String, Object>();
      outputs.put("writer", "done");
      return new ExecutionResult(outputs);
    }
  }

  private static class StateReaderExecutor implements NodeExecutor {
    private final CountDownLatch stateWritten;

    StateReaderExecutor(CountDownLatch stateWritten) {
      this.stateWritten = stateWritten;
    }

    @Override
    public String type() {
      return "state-reader";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) throws Exception {
      stateWritten.await(1000L, TimeUnit.MILLISECONDS);
      VariableValue value = context.getState().resolveRef(Arrays.asList("state_writer", "value"));
      Map<String, Object> outputs = new LinkedHashMap<String, Object>();
      outputs.put("observed", value == null ? "missing" : String.valueOf(value.getValue()));
      return new ExecutionResult(outputs);
    }
  }
}
