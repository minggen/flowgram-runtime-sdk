package wang.minggen.flowgram.runtime.api;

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
import wang.minggen.flowgram.runtime.observability.ExecutionTrace;
import wang.minggen.flowgram.runtime.schema.FlowGramNodeDataAdapter;
import wang.minggen.flowgram.runtime.util.Maps;

import java.util.LinkedHashMap;
import java.util.Map;

class WorkflowExecutionEngine {
  private final Map<String, NodeExecutor> executors;
  private final ExpressionService expressionService;
  private final int maxExecutionSteps;

  WorkflowExecutionEngine(Map<String, NodeExecutor> executors, ExpressionService expressionService,
                          int maxExecutionSteps) {
    this.executors = executors;
    this.expressionService = expressionService;
    this.maxExecutionSteps = maxExecutionSteps;
  }

  Map<String, Object> execute(String taskID, TaskRunInput input, ExecutionTrace trace) throws Exception {
    WorkflowDocument document = WorkflowDocument.from(input.getSchema());
    WorkflowNode node = document.getStart();
    WorkflowState state = new WorkflowState();
    state.init(input.getSchema());
    Map<String, Object> current = input.getInputs() == null
        ? Maps.emptyLinkedMap()
        : Maps.copy(input.getInputs());
    int executedSteps = 0;
    while (node != null) {
      executedSteps++;
      if (executedSteps > maxExecutionSteps) {
        throw new FlowRuntimeException(RuntimeErrorCode.MAX_EXECUTION_STEPS_EXCEEDED,
            "Max execution steps exceeded: " + maxExecutionSteps);
      }
      Map<String, Object> nodeInputs = Maps.copy(current);
      trace.nodeStart(taskID, node.getId(), node.getType(), nodeInputs, node.getData());
      if (RuntimeConstants.NODE_END.equals(node.getType())) {
        trace.nodeSuccess(taskID, node.getId(), node.getType(), current, current);
        return current;
      }
      String nextPortID = null;
      if (!RuntimeConstants.NODE_START.equals(node.getType())) {
        try {
          ExecutionResult result = executeNodeExecutor(taskID, node, current, state);
          current = new LinkedHashMap<String, Object>(result.getOutputs());
          current = NodeOutputResolver.applyDeclaredOutputs(node.getData(), current);
          Object selectedNextPort = current.remove(RuntimeConstants.NEXT_PORT_ID);
          nextPortID = selectedNextPort == null ? null : String.valueOf(selectedNextPort);
          if (nextPortID == null) {
            nextPortID = result.getBranch();
          }
        } catch (Exception exception) {
          trace.nodeFailed(taskID, node.getId(), node.getType(), nodeInputs, node.getData(), exception);
          throw exception;
        }
      }
      storeNodeOutputs(state, node.getId(), current);
      trace.nodeSuccess(taskID, node.getId(), node.getType(), nodeInputs, current, nextPortID, node.getData());
      if (node.getNext().isEmpty()) {
        return current;
      }
      WorkflowNode nextNode = nextPortID == null ? null : node.getNext(nextPortID);
      node = nextNode == null ? node.getNext().get(0) : nextNode;
    }
    return current;
  }

  Map<String, Object> executeNode(String taskID, NodeRunInput input, ExecutionTrace trace) throws Exception {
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
      if (RuntimeConstants.NODE_START.equals(node.getType())) {
        current = defaultsFromOutputs(node.getData(), current);
      } else if (RuntimeConstants.NODE_END.equals(node.getType())) {
        current = FlowGramNodeDataAdapter.resolveInputsValues(node.getData().get("inputsValues"), current, state,
            expressionService);
      } else {
        ExecutionResult result = executeNodeExecutor(taskID, node, current, state);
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
                                              WorkflowState state) throws Exception {
    NodeExecutor executor = executors.get(node.getType());
    if (executor == null) {
      throw new FlowRuntimeException(RuntimeErrorCode.NODE_EXECUTOR_NOT_FOUND,
          "No executor found for node type: " + node.getType());
    }
    return executor.execute(ExecutionContext.builder()
        .taskID(taskID)
        .nodeID(node.getId())
        .nodeType(node.getType())
        .nodeData(node.getData())
        .inputs(inputs)
        .state(state)
        .expressionService(expressionService)
        .build());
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
}
