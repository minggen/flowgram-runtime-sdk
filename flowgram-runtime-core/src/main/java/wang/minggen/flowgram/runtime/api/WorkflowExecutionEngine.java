package wang.minggen.flowgram.runtime.api;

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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

class WorkflowExecutionEngine {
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
    WorkflowNode node = start;
    Map<String, Object> current = inputs == null ? Maps.emptyLinkedMap() : Maps.copy(inputs);
    int executedSteps = 0;
    while (node != null) {
      checkCancellation(cancellationToken);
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
        return current;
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
        return current;
      }
      if (nextNodes.size() > 1) {
        return executeParallelBranches(taskID, nextNodes, current, state, trace, traceContext, cancellationToken);
      }
      node = nextNodes.get(0);
    }
    return current;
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
    Future<ExecutionResult> future = nodeExecutorService.submit(new Callable<ExecutionResult>() {
      @Override
      public ExecutionResult call() throws Exception {
        return executor.execute(context);
      }
    });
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

  private Map<String, Object> executeParallelBranches(final String taskID, List<WorkflowNode> nextNodes,
                                                      final Map<String, Object> inputs,
                                                      final WorkflowState state, final ExecutionTrace trace,
                                                      final NodeTraceContext traceContext,
                                                      final CancellationToken cancellationToken) throws Exception {
    List<CompletableFuture<BranchExecution>> futures =
        new ArrayList<CompletableFuture<BranchExecution>>();
    for (final WorkflowNode nextNode : nextNodes) {
      futures.add(CompletableFuture.supplyAsync(new java.util.function.Supplier<BranchExecution>() {
        @Override
        public BranchExecution get() {
          try {
            WorkflowState branchState = state.copy();
            Map<String, Object> outputs = executeFrom(taskID, nextNode, Maps.copy(inputs), branchState, trace,
                traceContext, cancellationToken);
            return new BranchExecution(outputs, branchState);
          } catch (Exception exception) {
            throw new CompletionException(exception);
          }
        }
      }, branchExecutorService));
    }
    List<BranchExecution> branchExecutions = new ArrayList<BranchExecution>();
    for (CompletableFuture<BranchExecution> future : futures) {
      try {
        branchExecutions.add(future.get());
      } catch (java.util.concurrent.ExecutionException exception) {
        cancelBranchFutures(futures);
        throw unwrapBranchFailure(exception);
      }
    }
    Map<String, Object> merged = mergeBranchOutputs(inputs, branchExecutions);
    boolean failOnStateConflict = ParallelMergeStrategy.ERROR_ON_CONFLICT.equals(parallelMergeStrategy);
    for (BranchExecution branchExecution : branchExecutions) {
      try {
        state.mergeFrom(branchExecution.getState(), failOnStateConflict);
      } catch (IllegalStateException exception) {
        throw new FlowRuntimeException(RuntimeErrorCode.PARALLEL_MERGE_CONFLICT, exception.getMessage(), exception);
      }
    }
    return merged;
  }

  private Map<String, Object> mergeBranchOutputs(Map<String, Object> inputs,
                                                 List<BranchExecution> branchExecutions) {
    if (ParallelMergeStrategy.COLLECT_ALL.equals(parallelMergeStrategy)) {
      Map<String, Object> merged = new LinkedHashMap<String, Object>(inputs);
      List<Map<String, Object>> branchOutputs = new ArrayList<Map<String, Object>>();
      for (BranchExecution branchExecution : branchExecutions) {
        branchOutputs.add(Maps.copy(branchExecution.getOutputs()));
      }
      merged.put("parallelResults", branchOutputs);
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

  private static class BranchExecution {
    private final Map<String, Object> outputs;
    private final WorkflowState state;

    BranchExecution(Map<String, Object> outputs, WorkflowState state) {
      this.outputs = outputs == null ? Maps.emptyLinkedMap() : outputs;
      this.state = state;
    }

    Map<String, Object> getOutputs() {
      return outputs;
    }

    WorkflowState getState() {
      return state;
    }
  }
}
