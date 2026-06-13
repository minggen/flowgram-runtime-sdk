package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.core.RuntimeDefaults;
import wang.minggen.flowgram.runtime.domain.validation.ValidationResult;
import wang.minggen.flowgram.runtime.domain.validation.WorkflowValidator;
import wang.minggen.flowgram.runtime.exception.FlowRuntimeException;
import wang.minggen.flowgram.runtime.exception.RuntimeErrorCode;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.AssignNodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.CodeNodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.ConditionNodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.HttpNodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.LlmNodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.LoopNodeExecutor;
import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;
import wang.minggen.flowgram.runtime.observability.ExecutionTrace;
import wang.minggen.flowgram.runtime.observability.ObservabilityOptions;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import wang.minggen.flowgram.runtime.server.DebugServerConfig;
import wang.minggen.flowgram.runtime.server.DebugHttpHandler;
import wang.minggen.flowgram.runtime.server.DebugServerInfo;
import wang.minggen.flowgram.runtime.server.RuntimeDebugHttpServer;
import wang.minggen.flowgram.runtime.store.MemoryRuntimeStore;
import wang.minggen.flowgram.runtime.store.RuntimeStore;
import wang.minggen.flowgram.runtime.util.RuntimeExecutors;

import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;

/**
 * 工作流运行时 API 的核心类型。
 */
public class WorkflowRuntime {
  private final ExecutorService executorService;
  private final ExecutorService branchExecutorService;
  private final ExecutorService nodeExecutorService;
  private final WorkflowValidator validator = new WorkflowValidator();
  private final WorkflowTaskManager taskManager;
  private final WorkflowExecutionEngine executionEngine;
  private final RuntimeDebugHttpServer debugHttpServer;
  private final DebugServerInfo serverInfo;
  private final ObservabilityOptions observabilityOptions;
  private final WorkflowStateStore stateStore;
  private final List<Closeable> closeables = new ArrayList<Closeable>();

  private WorkflowRuntime(ExecutorService executorService, Map<String, NodeExecutor> executors,
                          boolean debugServerEnabled, DebugServerConfig debugServerConfig,
                          ExpressionService expressionService, int maxExecutionSteps,
                          TaskRetentionOptions taskRetentionOptions,
                          ObservabilityOptions observabilityOptions,
                          WorkflowExecutionOptions executionOptions,
                          ParallelMergeStrategy parallelMergeStrategy,
                          RuntimeStore store) {
    this.executorService = executorService == null
        ? RuntimeExecutors.bounded("flowgram-runtime-worker",
            RuntimeDefaults.WORKER_CORE_THREADS,
            RuntimeDefaults.WORKER_MAX_THREADS,
            RuntimeDefaults.WORKER_QUEUE_CAPACITY)
        : executorService;
    this.branchExecutorService = RuntimeExecutors.bounded("flowgram-runtime-branch",
        RuntimeDefaults.WORKER_CORE_THREADS,
        RuntimeDefaults.WORKER_MAX_THREADS,
        RuntimeDefaults.WORKER_QUEUE_CAPACITY);
    this.nodeExecutorService = RuntimeExecutors.bounded("flowgram-runtime-node",
        RuntimeDefaults.WORKER_CORE_THREADS,
        RuntimeDefaults.WORKER_MAX_THREADS,
        RuntimeDefaults.WORKER_QUEUE_CAPACITY);
    this.stateStore = new WorkflowStateStore(store == null ? new MemoryRuntimeStore() : store);
    this.taskManager = new WorkflowTaskManager(taskRetentionOptions, this.stateStore);
    this.observabilityOptions = observabilityOptions == null ? ObservabilityOptions.defaults() : observabilityOptions;
    int executionSteps = maxExecutionSteps <= 0
        ? RuntimeConstants.DEFAULT_MAX_EXECUTION_STEPS
        : maxExecutionSteps;
    this.executionEngine = new WorkflowExecutionEngine(
        new ConcurrentHashMap<String, NodeExecutor>(executors),
        expressionService,
        branchExecutorService,
        nodeExecutorService,
        executionSteps,
        executionOptions,
        parallelMergeStrategy);
    collectCloseables(executors.values());
    RuntimeDebugHttpServer server = null;
    DebugServerInfo info = new DebugServerInfo(false, RuntimeConstants.LOCALHOST,
        RuntimeConstants.DEFAULT_DEBUG_SERVER_PORT);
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
    final ExecutionTrace trace = new ExecutionTrace(observabilityOptions, stateStore);
    final CancellationToken cancellationToken = new CancellationToken(stateStore, taskID);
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
              return executionEngine.execute(taskID, input, trace, cancellationToken);
            } catch (Exception exception) {
              throw new CompletionException(exception);
            }
          }
        }, executorService);
    taskManager.put(taskID, processing, trace, input.getInputs(), cancellationToken);
    return taskID;
  }

  public String runNode(final NodeRunInput input) {
    final String taskID = UUID.randomUUID().toString();
    final ExecutionTrace trace = new ExecutionTrace(observabilityOptions, stateStore);
    final CancellationToken cancellationToken = new CancellationToken(stateStore, taskID);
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
              return executionEngine.executeNode(taskID, input, trace, cancellationToken);
            } catch (Exception exception) {
              throw new CompletionException(exception);
            }
          }
        }, executorService);
    taskManager.put(taskID, processing, trace, input.getInputs(), cancellationToken);
    return taskID;
  }

  public Map<String, Object> awaitResult(String taskID, long timeoutMs) throws Exception {
    return taskManager.awaitResult(taskID, timeoutMs);
  }

  public Map<String, Object> result(String taskID) throws Exception {
    return taskManager.result(taskID);
  }

  public ValidationResult validate(WorkflowSchema schema) {
    return validator.validate(schema);
  }

  public TaskReport report(String taskID, long sinceVersion, long sinceSequence) {
    return taskManager.report(taskID, sinceVersion, sinceSequence);
  }

  public boolean cancel(String taskID) {
    return taskManager.cancel(taskID);
  }

  public CanvasState canvasState(String taskID, long sinceVersion) {
    return taskManager.canvasState(taskID, sinceVersion);
  }

  public List<ExecutionLog> logs(String taskID, long sinceSequence) {
    return taskManager.logs(taskID, sinceSequence);
  }

  public List<ExecutionEvent> events(String taskID, long sinceSequence) {
    return taskManager.events(taskID, sinceSequence);
  }

  public void registerDebugEndpoint(String endpoint, String method, DebugHttpHandler handler) {
    if (debugHttpServer != null) {
      debugHttpServer.registerEndpoint(endpoint, method, handler);
    }
  }

  public DebugServerInfo serverInfo() {
    return serverInfo;
  }

  public void shutdown() {
    if (debugHttpServer != null) {
      debugHttpServer.stop();
    }
    taskManager.clear();
    closeExecutorResources();
    nodeExecutorService.shutdownNow();
    branchExecutorService.shutdownNow();
    executorService.shutdownNow();
  }

  private void collectCloseables(Collection<NodeExecutor> executors) {
    for (NodeExecutor executor : executors) {
      if (executor instanceof Closeable) {
        closeables.add((Closeable) executor);
      }
    }
  }

  private void closeExecutorResources() {
    for (Closeable closeable : closeables) {
      try {
        closeable.close();
      } catch (IOException ignored) {
        // shutdown should continue closing the remaining resources
      }
    }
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
    private TaskRetentionOptions taskRetentionOptions = TaskRetentionOptions.defaults();
    private ObservabilityOptions observabilityOptions = ObservabilityOptions.defaults();
    private WorkflowExecutionOptions executionOptions = WorkflowExecutionOptions.defaults();
    private ParallelMergeStrategy parallelMergeStrategy = ParallelMergeStrategy.ERROR_ON_CONFLICT;
    private RuntimeStore store = new MemoryRuntimeStore();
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

    public Builder taskRetentionOptions(TaskRetentionOptions taskRetentionOptions) {
      this.taskRetentionOptions = taskRetentionOptions;
      return this;
    }

    public Builder observabilityOptions(ObservabilityOptions observabilityOptions) {
      this.observabilityOptions = observabilityOptions;
      return this;
    }

    public Builder executionOptions(WorkflowExecutionOptions executionOptions) {
      this.executionOptions = executionOptions;
      return this;
    }

    public Builder parallelMergeStrategy(ParallelMergeStrategy parallelMergeStrategy) {
      this.parallelMergeStrategy = parallelMergeStrategy;
      return this;
    }

    public Builder store(RuntimeStore store) {
      this.store = store;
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
        registerDefaultExecutor(new LoopNodeExecutor(expressionService));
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
          expressionService, maxExecutionSteps, taskRetentionOptions, observabilityOptions, executionOptions,
          parallelMergeStrategy, store);
    }

    private void registerDefaultExecutor(NodeExecutor executor) {
      if (!disabledExecutorTypes.contains(executor.type()) && !executors.containsKey(executor.type())) {
        executors.put(executor.type(), executor);
      }
    }
  }
}
