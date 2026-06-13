package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.exception.FlowRuntimeException;
import wang.minggen.flowgram.runtime.core.RuntimeConstants;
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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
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

  @Test
  void parallelBranchesWaitAtSharedJoinAndExecuteJoinOnce() throws Exception {
    CountDownLatch fastBranchFinished = new CountDownLatch(1);
    AtomicInteger joinExecutions = new AtomicInteger();
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .registerExecutor(new BranchValueExecutor("fast-branch", "fast", "A", fastBranchFinished, null))
        .registerExecutor(new BranchValueExecutor("slow-branch", "slow", "B", null, fastBranchFinished))
        .registerExecutor(new JoinRequiresBothBranchesExecutor(joinExecutions))
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(sharedJoinSchema(), new LinkedHashMap<String, Object>()));

      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(outputs).containsEntry("joined", "AB");
      assertThat(joinExecutions).hasValue(1);
    } finally {
      runtime.shutdown();
    }
  }

  @Test
  void parallelJoinDoesNotRunWhenConditionBranchChoosesAnotherPath() throws Exception {
    AtomicInteger joinExecutions = new AtomicInteger();
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .registerExecutor(new RouteAwayExecutor())
        .registerExecutor(new BranchValueExecutor("slow-branch", "slow", "B", null, null))
        .registerExecutor(new JoinShouldNotRunExecutor(joinExecutions))
        .build();
    try {
      String taskID = runtime.run(new TaskRunInput(branchSkipsSharedJoinSchema(), new LinkedHashMap<String, Object>()));

      Map<String, Object> outputs = runtime.awaitResult(taskID, 1000L);

      assertThat(outputs).containsEntry("skipped", true);
      assertThat(outputs).containsEntry("slow", "B");
      assertThat(joinExecutions).hasValue(0);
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

  private WorkflowSchema sharedJoinSchema() {
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(
        node("start_0", "start", null),
        node("fast", "fast-branch", null),
        node("slow", "slow-branch", null),
        node("join", "join-requires-both", null),
        node("end_0", "end", null)
    ));
    schema.setEdges(Arrays.asList(
        edge("start_0", "fast"),
        edge("start_0", "slow"),
        edge("fast", "join"),
        edge("slow", "join"),
        edge("join", "end_0")
    ));
    return schema;
  }

  private WorkflowSchema branchSkipsSharedJoinSchema() {
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(
        node("start_0", "start", null),
        node("route_away", "route-away", null),
        node("slow", "slow-branch", null),
        node("join", "join-should-not-run", null),
        node("skipped_end", "end", null),
        node("end_0", "end", null)
    ));
    schema.setEdges(Arrays.asList(
        edge("start_0", "route_away"),
        edge("start_0", "slow"),
        edge("route_away", "join", "join"),
        edge("route_away", "skipped_end", "skip"),
        edge("slow", "join"),
        edge("join", "end_0")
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

  private static class BranchValueExecutor implements NodeExecutor {
    private final String type;
    private final String key;
    private final String value;
    private final CountDownLatch signalAfterWrite;
    private final CountDownLatch waitBeforeWrite;

    BranchValueExecutor(String type, String key, String value,
                        CountDownLatch signalAfterWrite, CountDownLatch waitBeforeWrite) {
      this.type = type;
      this.key = key;
      this.value = value;
      this.signalAfterWrite = signalAfterWrite;
      this.waitBeforeWrite = waitBeforeWrite;
    }

    @Override
    public String type() {
      return type;
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) throws Exception {
      if (waitBeforeWrite != null) {
        waitBeforeWrite.await(1000L, TimeUnit.MILLISECONDS);
      }
      Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
      outputs.put(key, value);
      if (signalAfterWrite != null) {
        signalAfterWrite.countDown();
      }
      return new ExecutionResult(outputs);
    }
  }

  private static class JoinRequiresBothBranchesExecutor implements NodeExecutor {
    private final AtomicInteger executions;

    JoinRequiresBothBranchesExecutor(AtomicInteger executions) {
      this.executions = executions;
    }

    @Override
    public String type() {
      return "join-requires-both";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) {
      executions.incrementAndGet();
      Object fast = context.getInputs().get("fast");
      Object slow = context.getInputs().get("slow");
      if (fast == null || slow == null) {
        throw new IllegalStateException("join requires both branch outputs");
      }
      Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
      outputs.put("joined", String.valueOf(fast) + slow);
      return new ExecutionResult(outputs);
    }
  }

  private static class RouteAwayExecutor implements NodeExecutor {
    @Override
    public String type() {
      return "route-away";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) {
      Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
      outputs.put("skipped", true);
      outputs.put(RuntimeConstants.NEXT_PORT_ID, "skip");
      return new ExecutionResult(outputs, "skip");
    }
  }

  private static class JoinShouldNotRunExecutor implements NodeExecutor {
    private final AtomicInteger executions;

    JoinShouldNotRunExecutor(AtomicInteger executions) {
      this.executions = executions;
    }

    @Override
    public String type() {
      return "join-should-not-run";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) {
      executions.incrementAndGet();
      throw new IllegalStateException("join should not run when a branch selected another path");
    }
  }
}
