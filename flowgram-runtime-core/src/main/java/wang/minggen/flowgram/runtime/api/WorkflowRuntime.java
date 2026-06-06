package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.domain.document.WorkflowDocument;
import wang.minggen.flowgram.runtime.domain.document.WorkflowNode;
import wang.minggen.flowgram.runtime.domain.state.WorkflowState;
import wang.minggen.flowgram.runtime.domain.validation.ValidationResult;
import wang.minggen.flowgram.runtime.domain.validation.WorkflowValidator;
import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.exception.FlowRuntimeException;
import wang.minggen.flowgram.runtime.exception.RuntimeErrorCode;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeOutputResolver;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.AssignNodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.CodeNodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.ConditionNodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.HttpNodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.LlmNodeExecutor;
import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import wang.minggen.flowgram.runtime.observability.ExecutionTrace;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import wang.minggen.flowgram.runtime.schema.FlowGramNodeDataAdapter;
import wang.minggen.flowgram.runtime.server.DebugServerConfig;
import wang.minggen.flowgram.runtime.server.DebugServerInfo;
import wang.minggen.flowgram.runtime.server.RuntimeDebugHttpServer;

import java.util.Collections;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class WorkflowRuntime {
  private final Map<String, WorkflowTask> tasks = new ConcurrentHashMap<String, WorkflowTask>();
  private final Map<String, NodeExecutor> executors;
  private final ExecutorService executorService;
  private final WorkflowValidator validator = new WorkflowValidator();
  private final RuntimeDebugHttpServer debugHttpServer;
  private final DebugServerInfo serverInfo;
  private final ExpressionService expressionService;
  private final int maxExecutionSteps;

  private WorkflowRuntime(ExecutorService executorService, Map<String, NodeExecutor> executors,
                          boolean debugServerEnabled, DebugServerConfig debugServerConfig,
                          ExpressionService expressionService, int maxExecutionSteps) {
    this.executorService = executorService == null ? Executors.newCachedThreadPool() : executorService;
    this.executors = new ConcurrentHashMap<String, NodeExecutor>(executors);
    this.expressionService = expressionService;
    this.maxExecutionSteps = maxExecutionSteps <= 0
        ? RuntimeConstants.DEFAULT_MAX_EXECUTION_STEPS
        : maxExecutionSteps;
    RuntimeDebugHttpServer server = null;
    DebugServerInfo info = new DebugServerInfo(false, RuntimeConstants.LOCALHOST, RuntimeConstants.DEFAULT_DEBUG_SERVER_PORT);
    if (debugServerEnabled) {
      try {
        server = new RuntimeDebugHttpServer(this, debugServerConfig);
        server.start();
        info = server.info();
      } catch (java.io.IOException exception) {
        throw new FlowRuntimeException(RuntimeErrorCode.DEBUG_SERVER_START_FAILED,
            "Failed to start runtime debug http server", exception);
      }
    }
    this.debugHttpServer = server;
    this.serverInfo = info;
  }

  public static Builder builder() {
    return new Builder();
  }

  public String run(final TaskRunInput input) {
    final String taskID = UUID.randomUUID().toString();
    final ExecutionTrace trace = new ExecutionTrace();
    trace.init(input.getSchema());
    CompletableFuture<Map<String, Object>> processing =
        CompletableFuture.supplyAsync(new java.util.function.Supplier<Map<String, Object>>() {
          @Override
          public Map<String, Object> get() {
            ValidationResult validation = validator.validate(input.getSchema());
            if (!validation.isValid()) {
              throw new FlowRuntimeException(RuntimeErrorCode.SCHEMA_INVALID, validation.getErrors().toString());
            }
            try {
              return execute(taskID, input, trace);
            } catch (Exception exception) {
              throw new CompletionException(exception);
            }
          }
        }, executorService);
    tasks.put(taskID, new WorkflowTask(taskID, processing, trace, input.getInputs()));
    return taskID;
  }

  public String runNode(final NodeRunInput input) {
    final String taskID = UUID.randomUUID().toString();
    final ExecutionTrace trace = new ExecutionTrace();
    trace.init(input.getSchema());
    CompletableFuture<Map<String, Object>> processing =
        CompletableFuture.supplyAsync(new java.util.function.Supplier<Map<String, Object>>() {
          @Override
          public Map<String, Object> get() {
            ValidationResult validation = validator.validate(input.getSchema());
            if (!validation.isValid()) {
              throw new FlowRuntimeException(RuntimeErrorCode.SCHEMA_INVALID, validation.getErrors().toString());
            }
            try {
              return executeNode(taskID, input, trace);
            } catch (Exception exception) {
              throw new CompletionException(exception);
            }
          }
        }, executorService);
    tasks.put(taskID, new WorkflowTask(taskID, processing, trace, input.getInputs()));
    return taskID;
  }

  public Map<String, Object> awaitResult(String taskID, long timeoutMs) throws Exception {
    WorkflowTask task = tasks.get(taskID);
    if (task == null) {
      return null;
    }
    return task.getProcessing().get(timeoutMs, TimeUnit.MILLISECONDS);
  }

  public Map<String, Object> result(String taskID) throws Exception {
    WorkflowTask task = tasks.get(taskID);
    if (task == null || !task.getProcessing().isDone()) {
      return null;
    }
    return task.getProcessing().get();
  }

  public ValidationResult validate(WorkflowSchema schema) {
    return validator.validate(schema);
  }

  public TaskReport report(String taskID, long sinceVersion, long sinceSequence) {
    WorkflowTask task = tasks.get(taskID);
    Map<String, Object> flowGramReport = task == null
        ? missingTaskReport(taskID, new IllegalArgumentException("Task not found: " + taskID))
        : taskReport(taskID, task);
    return new TaskReport(taskID, canvasState(taskID, sinceVersion), logs(taskID, sinceSequence),
        events(taskID, sinceSequence), flowGramReport);
  }

  private Map<String, Object> taskReport(String taskID, WorkflowTask task) {
    Map<String, Object> cachedFinalReport = task.finalReport();
    if (cachedFinalReport != null) {
      return cachedFinalReport;
    }
    boolean done = task.getProcessing().isDone();
    boolean cancelled = task.getProcessing().isCancelled();
    if (!done && !cancelled) {
      return task.getTrace().report(taskID, task.getInputs(), null, false, false, null);
    }
    Map<String, Object> outputs = null;
    Throwable error = null;
    if (!cancelled) {
      try {
        outputs = task.getProcessing().get();
      } catch (Exception exception) {
        error = exception.getCause() == null ? exception : exception.getCause();
      }
    }
    return task.finalReport(task.getTrace().report(taskID, task.getInputs(), outputs, done, cancelled, error));
  }

  private Map<String, Object> missingTaskReport(String taskID, Throwable error) {
    long now = System.currentTimeMillis();
    Map<String, Object> status = new LinkedHashMap<String, Object>();
    status.put("status", "failed");
    status.put("terminated", true);
    status.put("startTime", now);
    status.put("endTime", now);
    status.put("timeCost", 0L);
    Map<String, Object> message = new LinkedHashMap<String, Object>();
    message.put("message", error == null ? "Task not found: " + taskID : error.getMessage());
    message.put("timestamp", now);
    Map<String, Object> messages = new LinkedHashMap<String, Object>();
    messages.put("error", Collections.singletonList(message));
    Map<String, Object> report = new LinkedHashMap<String, Object>();
    report.put("id", taskID);
    report.put("taskID", taskID);
    report.put("inputs", Collections.emptyMap());
    report.put("outputs", Collections.emptyMap());
    report.put("workflowStatus", status);
    report.put("reports", Collections.emptyMap());
    report.put("messages", messages);
    return report;
  }

  public boolean cancel(String taskID) {
    WorkflowTask task = tasks.get(taskID);
    return task != null && task.getProcessing().cancel(true);
  }

  public CanvasState canvasState(String taskID, long sinceVersion) {
    WorkflowTask task = tasks.get(taskID);
    return task == null ? null : task.getTrace().canvasState(taskID, sinceVersion);
  }

  public List<ExecutionLog> logs(String taskID, long sinceSequence) {
    WorkflowTask task = tasks.get(taskID);
    return task == null ? Collections.<ExecutionLog>emptyList() : task.getTrace().logs(sinceSequence);
  }

  public List<ExecutionEvent> events(String taskID, long sinceSequence) {
    WorkflowTask task = tasks.get(taskID);
    return task == null ? Collections.<ExecutionEvent>emptyList() : task.getTrace().events(sinceSequence);
  }

  public DebugServerInfo serverInfo() {
    return serverInfo;
  }

  public void shutdown() {
    if (debugHttpServer != null) {
      debugHttpServer.stop();
    }
    executorService.shutdownNow();
  }

  private Map<String, Object> execute(String taskID, TaskRunInput input, ExecutionTrace trace) throws Exception {
    WorkflowDocument document = WorkflowDocument.from(input.getSchema());
    WorkflowNode node = document.getStart();
    WorkflowState state = new WorkflowState();
    state.init(input.getSchema());
    Map<String, Object> current = input.getInputs() == null
        ? new LinkedHashMap<String, Object>()
        : new LinkedHashMap<String, Object>(input.getInputs());
    int executedSteps = 0;
    while (node != null) {
      executedSteps++;
      if (executedSteps > maxExecutionSteps) {
        throw new FlowRuntimeException(RuntimeErrorCode.MAX_EXECUTION_STEPS_EXCEEDED,
            "Max execution steps exceeded: " + maxExecutionSteps);
      }
      Map<String, Object> nodeInputs = new LinkedHashMap<String, Object>(current);
      trace.nodeStart(taskID, node.getId(), node.getType(), nodeInputs, node.getData());
      if (RuntimeConstants.NODE_END.equals(node.getType())) {
        trace.nodeSuccess(taskID, node.getId(), node.getType(), current, current);
        return current;
      }
      String nextPortID = null;
      if (!RuntimeConstants.NODE_START.equals(node.getType())) {
        try {
          NodeExecutor executor = executors.get(node.getType());
          if (executor == null) {
            throw new FlowRuntimeException(RuntimeErrorCode.NODE_EXECUTOR_NOT_FOUND,
                "No executor found for node type: " + node.getType());
          }
          ExecutionResult result = executor.execute(ExecutionContext.builder()
              .taskID(taskID)
              .nodeID(node.getId())
              .nodeType(node.getType())
              .nodeData(node.getData())
              .inputs(current)
              .state(state)
              .expressionService(expressionService)
              .build());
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

  private Map<String, Object> executeNode(String taskID, NodeRunInput input, ExecutionTrace trace) throws Exception {
    WorkflowDocument document = WorkflowDocument.from(input.getSchema());
    WorkflowNode node = document.getNode(input.getNodeID());
    if (node == null) {
      throw new FlowRuntimeException(RuntimeErrorCode.NODE_NOT_FOUND, "Workflow node not found: " + input.getNodeID());
    }
    WorkflowState state = new WorkflowState();
    state.init(input.getSchema());
    Map<String, Object> current = input.getInputs() == null
        ? new LinkedHashMap<String, Object>()
        : new LinkedHashMap<String, Object>(input.getInputs());
    Map<String, Object> nodeInputs = new LinkedHashMap<String, Object>(current);
    trace.nodeStart(taskID, node.getId(), node.getType(), nodeInputs, node.getData());
    try {
      if (RuntimeConstants.NODE_START.equals(node.getType())) {
        current = defaultsFromOutputs(node.getData(), current);
      } else if (RuntimeConstants.NODE_END.equals(node.getType())) {
        current = FlowGramNodeDataAdapter.resolveInputsValues(node.getData().get("inputsValues"), current, state,
            expressionService);
      } else {
        NodeExecutor executor = executors.get(node.getType());
        if (executor == null) {
          throw new FlowRuntimeException(RuntimeErrorCode.NODE_EXECUTOR_NOT_FOUND,
              "No executor found for node type: " + node.getType());
        }
        ExecutionResult result = executor.execute(ExecutionContext.builder()
            .taskID(taskID)
            .nodeID(node.getId())
            .nodeType(node.getType())
            .nodeData(node.getData())
            .inputs(current)
            .state(state)
            .expressionService(expressionService)
            .build());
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

  public static class Builder {
    private ExecutorService executorService;
    private boolean debugServerEnabled;
    private String debugServerHost;
    private int debugServerPort;
    private String debugServerContextPath;
    private long debugServerAwaitTimeoutMs;
    private boolean debugServerFlowEditorEnabled = true;
    private String debugServerFlowEditorPath;
    private String debugServerFlowEditorResourceRoot;
    private int maxExecutionSteps = RuntimeConstants.DEFAULT_MAX_EXECUTION_STEPS;
    private int scriptCacheSize = RuntimeConstants.DEFAULT_SCRIPT_CACHE_SIZE;
    private boolean registerDefaultExecutors = true;
    private final Map<String, NodeExecutor> executors = new ConcurrentHashMap<String, NodeExecutor>();
    private final Set<String> disabledExecutorTypes = new HashSet<String>();

    public Builder registerDefaultExecutors(boolean registerDefaultExecutors) {
      this.registerDefaultExecutors = registerDefaultExecutors;
      return this;
    }

    public Builder executorService(ExecutorService executorService) {
      this.executorService = executorService;
      return this;
    }

    public Builder debugServerEnabled(boolean debugServerEnabled) {
      this.debugServerEnabled = debugServerEnabled;
      return this;
    }

    public Builder debugServerPort(int debugServerPort) {
      this.debugServerPort = debugServerPort;
      return this;
    }

    public Builder debugServerHost(String debugServerHost) {
      this.debugServerHost = debugServerHost;
      return this;
    }

    public Builder debugServerContextPath(String debugServerContextPath) {
      this.debugServerContextPath = debugServerContextPath;
      return this;
    }

    public Builder debugServerAwaitTimeoutMs(long debugServerAwaitTimeoutMs) {
      this.debugServerAwaitTimeoutMs = debugServerAwaitTimeoutMs;
      return this;
    }

    public Builder debugServerFlowEditorEnabled(boolean debugServerFlowEditorEnabled) {
      this.debugServerFlowEditorEnabled = debugServerFlowEditorEnabled;
      return this;
    }

    public Builder debugServerFlowEditorPath(String debugServerFlowEditorPath) {
      this.debugServerFlowEditorPath = debugServerFlowEditorPath;
      return this;
    }

    public Builder debugServerFlowEditorResourceRoot(String debugServerFlowEditorResourceRoot) {
      this.debugServerFlowEditorResourceRoot = debugServerFlowEditorResourceRoot;
      return this;
    }

    public Builder maxExecutionSteps(int maxExecutionSteps) {
      this.maxExecutionSteps = maxExecutionSteps;
      return this;
    }

    public Builder scriptCacheSize(int scriptCacheSize) {
      this.scriptCacheSize = scriptCacheSize;
      return this;
    }

    public Builder registerExecutor(NodeExecutor executor) {
      if (executor != null) {
        disabledExecutorTypes.remove(executor.type());
        this.executors.put(executor.type(), executor);
      }
      return this;
    }

    public Builder registerExecutors(Collection<? extends NodeExecutor> executors) {
      if (executors != null) {
        for (NodeExecutor executor : executors) {
          registerExecutor(executor);
        }
      }
      return this;
    }

    public Builder unregisterExecutor(String type) {
      if (type != null) {
        disabledExecutorTypes.add(type);
        executors.remove(type);
      }
      return this;
    }

    public WorkflowRuntime build() {
      ExpressionService expressionService = new ExpressionService(scriptCacheSize);
      if (registerDefaultExecutors) {
        registerDefaultExecutor(new LlmNodeExecutor());
        registerDefaultExecutor(new CodeNodeExecutor(expressionService));
        registerDefaultExecutor(new HttpNodeExecutor());
        registerDefaultExecutor(new AssignNodeExecutor(expressionService));
        registerDefaultExecutor(new ConditionNodeExecutor(expressionService));
      }
      DebugServerConfig debugConfig = DebugServerConfig.builder()
          .host(debugServerHost)
          .port(debugServerPort)
          .contextPath(debugServerContextPath)
          .awaitTimeoutMs(debugServerAwaitTimeoutMs)
          .flowEditorEnabled(debugServerFlowEditorEnabled)
          .flowEditorPath(debugServerFlowEditorPath)
          .flowEditorResourceRoot(debugServerFlowEditorResourceRoot)
          .build();
      return new WorkflowRuntime(executorService, executors, debugServerEnabled, debugConfig,
          expressionService, maxExecutionSteps);
    }

    private void registerDefaultExecutor(NodeExecutor executor) {
      if (!disabledExecutorTypes.contains(executor.type()) && !executors.containsKey(executor.type())) {
        executors.put(executor.type(), executor);
      }
    }
  }
}
