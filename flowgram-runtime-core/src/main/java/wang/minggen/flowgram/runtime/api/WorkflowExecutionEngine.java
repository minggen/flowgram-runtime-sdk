package wang.minggen.flowgram.runtime.api;

import lombok.Getter;
import wang.minggen.flowgram.runtime.core.FlowValueFields;
import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.domain.document.WorkflowDocument;
import wang.minggen.flowgram.runtime.domain.document.WorkflowNode;
import wang.minggen.flowgram.runtime.domain.state.WorkflowState;
import wang.minggen.flowgram.runtime.exception.FlowRuntimeException;
import wang.minggen.flowgram.runtime.exception.RuntimeErrorCode;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.node.NodeOutputResolver;
import wang.minggen.flowgram.runtime.node.NodeTraceContext;
import wang.minggen.flowgram.runtime.node.SubWorkflowExecutor;
import wang.minggen.flowgram.runtime.observability.ExecutionTrace;
import wang.minggen.flowgram.runtime.schema.FlowGramNodeDataAdapter;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.util.Maps;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 工作流运行时 API 的核心类型。
 */
class WorkflowExecutionEngine {
  private static final String PARALLEL_RESULTS_KEY = "parallelResults";

  private final Map<String, NodeExecutor> executors;
  private final ExpressionService expressionService;
  private final ExecutorService branchExecutorService;
  private final ExecutorService nodeExecutorService;
  private final int maxExecutionSteps;
  private final WorkflowExecutionOptions executionOptions;
  private final ParallelMergeStrategy parallelMergeStrategy;

  WorkflowExecutionEngine(Map<String, NodeExecutor> executors, ExpressionService expressionService,
                          ExecutorService branchExecutorService, ExecutorService nodeExecutorService,
                          int maxExecutionSteps, WorkflowExecutionOptions executionOptions,
                          ParallelMergeStrategy parallelMergeStrategy) {
    this.executors = executors;
    this.expressionService = expressionService;
    this.branchExecutorService = branchExecutorService;
    this.nodeExecutorService = nodeExecutorService;
    this.maxExecutionSteps = maxExecutionSteps;
    this.executionOptions = executionOptions == null ? WorkflowExecutionOptions.defaults() : executionOptions;
    this.parallelMergeStrategy = parallelMergeStrategy == null
        ? ParallelMergeStrategy.ERROR_ON_CONFLICT
        : parallelMergeStrategy;
  }

  Map<String, Object> execute(String taskID, TaskRunInput input, ExecutionTrace trace,
                              CancellationToken cancellationToken) throws Exception {
    WorkflowDocument document = WorkflowDocument.from(input.getSchema());
    WorkflowState state = new WorkflowState();
    state.init(input.getSchema());
    Map<String, Object> current = input.getInputs() == null
        ? Maps.emptyLinkedMap()
        : Maps.copy(input.getInputs());
    return executeFrom(taskID, document.getStart(), current, state, trace, NodeTraceContext.empty(),
        cancellationToken);
  }

  private Map<String, Object> executeFrom(String taskID, WorkflowNode start, Map<String, Object> inputs,
                                          WorkflowState state, ExecutionTrace trace, NodeTraceContext traceContext,
                                          CancellationToken cancellationToken)
      throws Exception {
    return executeUntil(taskID, start, inputs, state, trace, traceContext, cancellationToken,
        Collections.<String>emptySet()).getOutputs();
  }

  private ExecutionOutcome executeUntil(String taskID, WorkflowNode start, Map<String, Object> inputs,
                                        WorkflowState state, ExecutionTrace trace, NodeTraceContext traceContext,
                                        CancellationToken cancellationToken, Set<String> stopBeforeNodeIDs)
      throws Exception {
    WorkflowNode node = start;
    Map<String, Object> current = inputs == null ? Maps.emptyLinkedMap() : Maps.copy(inputs);
    int executedSteps = 0;
    while (node != null) {
      checkCancellation(cancellationToken);
      // 并行分支遇到候选汇合节点时先停住，不直接执行该节点。
      // 是否真正进入汇合节点，要等所有分支完成后由主流程统一判断。
      if (stopBeforeNodeIDs.contains(node.getId())) {
        return new ExecutionOutcome(current, true);
      }
      executedSteps++;
      if (executedSteps > maxExecutionSteps) {
        throw new FlowRuntimeException(RuntimeErrorCode.MAX_EXECUTION_STEPS_EXCEEDED,
            "Max execution steps exceeded: " + maxExecutionSteps);
      }
      Map<String, Object> nodeInputs = Maps.copy(current);
      trace.nodeStart(taskID, node.getId(), node.getType(), nodeInputs, node.getData(),
          traceContext.getLoopID(), traceContext.getLoopIteration(), traceContext.getLoopItem());
      if (terminalNode(node)) {
        trace.nodeSuccess(taskID, node.getId(), node.getType(), current, current, null, node.getData(),
            traceContext.getLoopID(), traceContext.getLoopIteration(), traceContext.getLoopItem());
        return new ExecutionOutcome(current, false);
      }
      String nextPortID = null;
      if (!startNode(node)) {
        try {
          ExecutionResult result = executeNodeExecutor(taskID, node, current, state, trace, cancellationToken);
          current = new LinkedHashMap<String, Object>(result.getOutputs());
          current = NodeOutputResolver.applyDeclaredOutputs(node.getData(), current);
          Object selectedNextPort = current.remove(RuntimeConstants.NEXT_PORT_ID);
          nextPortID = selectedNextPort == null ? null : String.valueOf(selectedNextPort);
          if (nextPortID == null) {
            nextPortID = result.getBranch();
          }
        } catch (Exception exception) {
          trace.nodeFailed(taskID, node.getId(), node.getType(), nodeInputs, node.getData(), exception,
              traceContext.getLoopID(), traceContext.getLoopIteration(), traceContext.getLoopItem());
          throw exception;
        }
      }
      storeNodeOutputs(state, node.getId(), current);
      trace.nodeSuccess(taskID, node.getId(), node.getType(), nodeInputs, current, nextPortID, node.getData(),
          traceContext.getLoopID(), traceContext.getLoopIteration(), traceContext.getLoopItem());
      List<WorkflowNode> nextNodes = selectNextNodes(node, nextPortID);
      if (nextNodes.isEmpty()) {
        return new ExecutionOutcome(current, false);
      }
      if (nextNodes.size() > 1) {
        // 当前节点同时流向多个后继节点，进入并行执行。
        // 并行分支会复制当前输入和状态，避免分支之间提前互相污染。
        ParallelExecution parallel = executeParallelBranches(taskID, nextNodes, current, state, trace, traceContext,
            cancellationToken);
        current = parallel.getOutputs();
        if (parallel.getJoinNode() == null) {
          // 没有找到有效汇合点，或存在分支运行时选择了其他路径。
          // 这种情况下只返回已合并的分支结果，不再强行执行静态图上的 join。
          return new ExecutionOutcome(current, false);
        }
        // 所有分支都真实执行到了同一个汇合节点前，主流程从该 join 继续执行一次。
        node = parallel.getJoinNode();
        continue;
      }
      node = nextNodes.get(0);
    }
    return new ExecutionOutcome(current, false);
  }

  Map<String, Object> executeNode(String taskID, NodeRunInput input, ExecutionTrace trace,
                                  CancellationToken cancellationToken) throws Exception {
    WorkflowDocument document = WorkflowDocument.from(input.getSchema());
    WorkflowNode node = document.getNode(input.getNodeID());
    if (node == null) {
      throw new FlowRuntimeException(RuntimeErrorCode.NODE_NOT_FOUND, "Workflow node not found: " + input.getNodeID());
    }
    WorkflowState state = new WorkflowState();
    state.init(input.getSchema());
    Map<String, Object> current = input.getInputs() == null
        ? Maps.emptyLinkedMap()
        : Maps.copy(input.getInputs());
    Map<String, Object> nodeInputs = Maps.copy(current);
    trace.nodeStart(taskID, node.getId(), node.getType(), nodeInputs, node.getData());
    try {
      checkCancellation(cancellationToken);
      if (RuntimeConstants.NODE_START.equals(node.getType())) {
        current = defaultsFromOutputs(node.getData(), current);
      } else if (RuntimeConstants.NODE_END.equals(node.getType())) {
        current = FlowGramNodeDataAdapter.resolveInputsValues(node.getData().get(FlowValueFields.INPUTS_VALUES), current, state,
            expressionService);
      } else {
        ExecutionResult result = executeNodeExecutor(taskID, node, current, state, trace, cancellationToken);
        current = new LinkedHashMap<String, Object>(result.getOutputs());
        current = NodeOutputResolver.applyDeclaredOutputs(node.getData(), current);
        current.remove(RuntimeConstants.NEXT_PORT_ID);
        trace.nodeSuccess(taskID, node.getId(), node.getType(), nodeInputs, current, result.getBranch(), node.getData());
        storeNodeOutputs(state, node.getId(), current);
        return current;
      }
      trace.nodeSuccess(taskID, node.getId(), node.getType(), nodeInputs, current, null, node.getData());
      storeNodeOutputs(state, node.getId(), current);
      return current;
    } catch (Exception exception) {
      trace.nodeFailed(taskID, node.getId(), node.getType(), nodeInputs, node.getData(), exception);
      throw exception;
    }
  }

  private ExecutionResult executeNodeExecutor(String taskID, WorkflowNode node, Map<String, Object> inputs,
                                              WorkflowState state, final ExecutionTrace trace,
                                              final CancellationToken cancellationToken) throws Exception {
    NodeExecutor executor = executors.get(node.getType());
    if (executor == null) {
      throw new FlowRuntimeException(RuntimeErrorCode.NODE_EXECUTOR_NOT_FOUND,
          "No executor found for node type: " + node.getType());
    }
    final ExecutionContext context = ExecutionContext.builder()
        .taskID(taskID)
        .nodeID(node.getId())
        .nodeType(node.getType())
        .nodeData(node.getData())
        .inputs(inputs)
        .state(state)
        .cancellationToken(cancellationToken)
        .expressionService(expressionService)
        .blocks(node.getBlocks())
        .edges(node.getEdges())
        .subWorkflowExecutor(new SubWorkflowExecutor() {
          @Override
          public Map<String, Object> execute(List<WorkflowNodeSchema> nodes, List<WorkflowEdgeSchema> edges,
                                             Map<String, Object> inputs, WorkflowState state,
                                             NodeTraceContext traceContext) throws Exception {
            WorkflowDocument document = WorkflowDocument.from(nodes, edges);
            return executeFrom(taskID, document.getBlockStart(), inputs, state, trace,
                traceContext == null ? NodeTraceContext.empty() : traceContext, cancellationToken);
          }
        })
        .build();
    return executeWithTimeout(node, executor, context);
  }

  private ExecutionResult executeWithTimeout(final WorkflowNode node, final NodeExecutor executor,
                                             final ExecutionContext context) throws Exception {
    checkCancellation(context.getCancellationToken());
    long timeoutMs = executionOptions.getDefaultNodeTimeoutMs();
    if (timeoutMs <= 0L) {
      return executor.execute(context);
    }
    Future<ExecutionResult> future = nodeExecutorService.submit(() -> executor.execute(context));
    try {
      return future.get(timeoutMs, TimeUnit.MILLISECONDS);
    } catch (TimeoutException exception) {
      future.cancel(true);
      throw new FlowRuntimeException(RuntimeErrorCode.NODE_EXECUTION_TIMEOUT,
          "Node execution timed out after " + timeoutMs + "ms: " + node.getId(), exception);
    } catch (ExecutionException exception) {
      Throwable cause = exception.getCause();
      if (cause instanceof Exception) {
        throw (Exception) cause;
      }
      throw new RuntimeException(cause);
    }
  }

  private void checkCancellation(CancellationToken cancellationToken) {
    if (cancellationToken != null && cancellationToken.isCancellationRequested()) {
      throw new FlowRuntimeException(RuntimeErrorCode.TASK_CANCELLED, "Task execution cancelled");
    }
  }

  private List<WorkflowNode> selectNextNodes(WorkflowNode node, String nextPortID) {
    if (nextPortID != null) {
      WorkflowNode selected = node.getNext(nextPortID);
      if (selected != null) {
        List<WorkflowNode> selectedNodes = new ArrayList<WorkflowNode>();
        selectedNodes.add(selected);
        return selectedNodes;
      }
    }
    if (!node.getDefaultNext().isEmpty()) {
      return node.getDefaultNext();
    }
    return node.getNext().isEmpty() ? java.util.Collections.<WorkflowNode>emptyList() : node.getNext().subList(0, 1);
  }

  private ParallelExecution executeParallelBranches(final String taskID, List<WorkflowNode> nextNodes,
                                                    final Map<String, Object> inputs,
                                                    final WorkflowState state, final ExecutionTrace trace,
                                                    final NodeTraceContext traceContext,
                                                    final CancellationToken cancellationToken) throws Exception {
    // 这里先用静态图找到“可能的”共同可达节点，作为候选 join。
    // 后面还会检查每条分支本次运行是否真的停在这个节点前，避免条件分支绕路时误执行 join。
    final WorkflowNode joinNode = findFirstCommonReachableNode(nextNodes);
    final Set<String> stopBeforeNodeIDs = joinNode == null
        ? Collections.<String>emptySet()
        : Collections.singleton(joinNode.getId());
    List<CompletableFuture<BranchExecution>> futures =
        new ArrayList<CompletableFuture<BranchExecution>>();
    for (final WorkflowNode nextNode : nextNodes) {
      futures.add(CompletableFuture.supplyAsync(() -> {
        try {
          // 每条并行分支都使用状态快照运行，分支完成后再按合并策略写回主状态。
          WorkflowState branchState = state.copy();
          ExecutionOutcome outcome = executeUntil(taskID, nextNode, Maps.copy(inputs), branchState, trace,
              traceContext, cancellationToken, stopBeforeNodeIDs);
          return new BranchExecution(outcome.getOutputs(), branchState, outcome.isStoppedBeforeJoin());
        } catch (Exception exception) {
          throw new CompletionException(exception);
        }
      }, branchExecutorService));
    }
    List<BranchExecution> branchExecutions = new ArrayList<BranchExecution>();
    for (CompletableFuture<BranchExecution> future : futures) {
      try {
        // future.get() 会等待慢分支完成；快分支已经在候选 join 前返回，不会越过汇合点先执行。
        branchExecutions.add(future.get());
      } catch (java.util.concurrent.ExecutionException exception) {
        cancelBranchFutures(futures);
        throw unwrapBranchFailure(exception);
      }
    }
    // 快分支会停在共享 join 前，在这里等待慢分支。
    // 只有所有分支都实际到达 join 前，join 节点才会在主流程里执行一次。
    Map<String, Object> merged = mergeBranchOutputs(inputs, branchExecutions);
    boolean failOnStateConflict = ParallelMergeStrategy.ERROR_ON_CONFLICT.equals(parallelMergeStrategy);
    for (BranchExecution branchExecution : branchExecutions) {
      try {
        state.mergeFrom(branchExecution.getState(), failOnStateConflict);
      } catch (IllegalStateException exception) {
        throw new FlowRuntimeException(RuntimeErrorCode.PARALLEL_MERGE_CONFLICT, exception.getMessage(), exception);
      }
    }
    return new ParallelExecution(merged, allBranchesStoppedBeforeJoin(branchExecutions) ? joinNode : null);
  }

  private boolean allBranchesStoppedBeforeJoin(List<BranchExecution> branchExecutions) {
    // 注意：静态可达不等于运行时可达。
    // 条件节点可能选择其他 port，循环/分支也可能提前结束，所以必须看本次执行结果。
    for (BranchExecution branchExecution : branchExecutions) {
      if (!branchExecution.isStoppedBeforeJoin()) {
        return false;
      }
    }
    return true;
  }

  private WorkflowNode findFirstCommonReachableNode(List<WorkflowNode> branchRoots) {
    if (branchRoots == null || branchRoots.size() < 2) {
      return null;
    }
    List<WorkflowNode> firstBranchOrder = reachableInBreadthFirstOrder(branchRoots.get(0));
    List<Set<String>> reachableNodeIDs = new ArrayList<Set<String>>();
    for (int i = 1; i < branchRoots.size(); i++) {
      reachableNodeIDs.add(reachableNodeIDs(branchRoots.get(i)));
    }
    for (WorkflowNode candidate : firstBranchOrder) {
      // 使用第一条分支的广度优先顺序作为候选顺序，找到最靠近分叉点的共同可达节点。
      boolean common = true;
      for (Set<String> reachable : reachableNodeIDs) {
        if (!reachable.contains(candidate.getId())) {
          common = false;
          break;
        }
      }
      if (common) {
        return candidate;
      }
    }
    return null;
  }

  private Set<String> reachableNodeIDs(WorkflowNode start) {
    Set<String> nodeIDs = new HashSet<String>();
    for (WorkflowNode node : reachableInBreadthFirstOrder(start)) {
      nodeIDs.add(node.getId());
    }
    return nodeIDs;
  }

  private List<WorkflowNode> reachableInBreadthFirstOrder(WorkflowNode start) {
    List<WorkflowNode> ordered = new ArrayList<WorkflowNode>();
    Set<String> visited = new HashSet<String>();
    Queue<WorkflowNode> queue = new java.util.ArrayDeque<WorkflowNode>();
    queue.add(start);
    while (!queue.isEmpty()) {
      WorkflowNode current = queue.remove();
      if (!visited.add(current.getId())) {
        continue;
      }
      ordered.add(current);
      queue.addAll(current.getNext());
    }
    return ordered;
  }

  private Map<String, Object> mergeBranchOutputs(Map<String, Object> inputs,
                                                 List<BranchExecution> branchExecutions) {
    if (ParallelMergeStrategy.COLLECT_ALL.equals(parallelMergeStrategy)) {
      Map<String, Object> merged = new LinkedHashMap<String, Object>(inputs);
      List<Map<String, Object>> branchOutputs = new ArrayList<Map<String, Object>>();
      for (BranchExecution branchExecution : branchExecutions) {
        branchOutputs.add(Maps.copy(branchExecution.getOutputs()));
      }
      merged.put(PARALLEL_RESULTS_KEY, branchOutputs);
      return merged;
    }
    Map<String, Object> merged = new LinkedHashMap<String, Object>(inputs);
    boolean failOnConflict = ParallelMergeStrategy.ERROR_ON_CONFLICT.equals(parallelMergeStrategy);
    for (BranchExecution branchExecution : branchExecutions) {
      for (Map.Entry<String, Object> entry : branchExecution.getOutputs().entrySet()) {
        if (failOnConflict && merged.containsKey(entry.getKey())
            && !Objects.equals(merged.get(entry.getKey()), entry.getValue())) {
          throw new FlowRuntimeException(RuntimeErrorCode.PARALLEL_MERGE_CONFLICT,
              "Parallel branch output conflict on key: " + entry.getKey());
        }
        merged.put(entry.getKey(), entry.getValue());
      }
    }
    return merged;
  }

  private void cancelBranchFutures(List<CompletableFuture<BranchExecution>> futures) {
    for (CompletableFuture<BranchExecution> future : futures) {
      if (!future.isDone()) {
        future.cancel(true);
      }
    }
  }

  private Exception unwrapBranchFailure(java.util.concurrent.ExecutionException exception) {
    Throwable cause = exception.getCause();
    if (cause instanceof CompletionException && cause.getCause() != null) {
      cause = cause.getCause();
    }
    if (cause instanceof Exception) {
      return (Exception) cause;
    }
    return new RuntimeException(cause);
  }

  private boolean startNode(WorkflowNode node) {
    return RuntimeConstants.NODE_START.equals(node.getType())
        || RuntimeConstants.NODE_BLOCK_START.equals(node.getType());
  }

  private boolean terminalNode(WorkflowNode node) {
    return RuntimeConstants.NODE_END.equals(node.getType())
        || RuntimeConstants.NODE_BLOCK_END.equals(node.getType());
  }

  private void storeNodeOutputs(WorkflowState state, String nodeID, Map<String, Object> outputs) {
    if (state == null || outputs == null) {
      return;
    }
    for (Map.Entry<String, Object> entry : outputs.entrySet()) {
      state.setVariable(nodeID, entry.getKey(), entry.getValue(), null, null);
    }
  }

  private Map<String, Object> defaultsFromOutputs(Map<String, Object> nodeData, Map<String, Object> fallback) {
    return NodeOutputResolver.applyDeclaredOutputs(nodeData, fallback);
  }

  @Getter
  private static class BranchExecution {
    private final Map<String, Object> outputs;
    private final WorkflowState state;
    // true 表示该分支本次运行确实停在候选 join 前，而不是走到了终点或其他路径。
    private final boolean stoppedBeforeJoin;

    BranchExecution(Map<String, Object> outputs, WorkflowState state, boolean stoppedBeforeJoin) {
      this.outputs = outputs == null ? Maps.emptyLinkedMap() : outputs;
      this.state = state;
      this.stoppedBeforeJoin = stoppedBeforeJoin;
    }
  }

  @Getter
  private static class ExecutionOutcome {
    private final Map<String, Object> outputs;
    // 用来区分“正常结束”和“为了等待并行 join 主动暂停”。
    private final boolean stoppedBeforeJoin;

    ExecutionOutcome(Map<String, Object> outputs, boolean stoppedBeforeJoin) {
      this.outputs = outputs == null ? Maps.emptyLinkedMap() : outputs;
      this.stoppedBeforeJoin = stoppedBeforeJoin;
    }
  }

  @Getter
  private static class ParallelExecution {
    private final Map<String, Object> outputs;
    private final WorkflowNode joinNode;

    ParallelExecution(Map<String, Object> outputs, WorkflowNode joinNode) {
      this.outputs = outputs == null ? Maps.emptyLinkedMap() : outputs;
      this.joinNode = joinNode;
    }
  }
}
