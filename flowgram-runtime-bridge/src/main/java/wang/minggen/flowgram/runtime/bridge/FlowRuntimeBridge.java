package wang.minggen.flowgram.runtime.bridge;

import wang.minggen.flowgram.runtime.api.TaskRunInput;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.core.RuntimeApiFields;
import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.exception.FlowRuntimeException;
import wang.minggen.flowgram.runtime.exception.RuntimeErrorCode;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.server.DebugHttpHandler;
import wang.minggen.flowgram.runtime.server.DebugHttpRequest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 前后端桥接层的核心类型。
 */
public class FlowRuntimeBridge {
  private final WorkflowRuntime runtime;
  private final CanvasRepository canvasRepository;
  private final ComponentRegistry componentRegistry;
  private final long runTimeoutMs;

  private FlowRuntimeBridge(Builder builder) {
    if (builder.runtime == null) {
      this.runtime = WorkflowRuntime.builder()
          .registerExecutors(builder.executors)
          .build();
    } else {
      this.runtime = builder.runtime;
    }
    this.canvasRepository = builder.canvasRepository == null
        ? new InMemoryCanvasRepository()
        : builder.canvasRepository;
    this.componentRegistry = builder.componentRegistry == null
        ? new ComponentRegistry()
        : builder.componentRegistry;
    this.componentRegistry.registerAll(builder.components);
    this.runTimeoutMs = builder.runTimeoutMs <= 0L ? RuntimeConstants.DEFAULT_AWAIT_TIMEOUT_MS : builder.runTimeoutMs;
    registerDebugEndpoints();
  }

  public static Builder builder() {
    return new Builder();
  }

  public void saveCanvas(BridgeCanvas canvas) {
    canvasRepository.save(canvas);
  }

  public BridgeCanvas loadCanvas(String bizType, String bizId) {
    return canvasRepository.load(bizType, bizId);
  }

  public List<BridgeCanvas> listCanvases(CanvasQuery query) {
    return canvasRepository.list(query);
  }

  public boolean deleteCanvas(String bizType, String bizId) {
    return canvasRepository.delete(bizType, bizId);
  }

  public List<CanvasVersion> canvasHistory(String bizType, String bizId) {
    return canvasRepository.history(bizType, bizId);
  }

  public BridgeCanvas loadCanvasVersion(String bizType, String bizId, String version) {
    return canvasRepository.loadVersion(bizType, bizId, version);
  }

  public BridgeRunResult runCanvas(BridgeRunRequest request) throws Exception {
    BridgeCanvas canvas = loadCanvas(request.getBizType(), request.getBizId());
    if (canvas == null) {
      throw new FlowRuntimeException(RuntimeErrorCode.TASK_NOT_FOUND,
          "Canvas not found: " + request.getBizType() + "/" + request.getBizId());
    }
    String taskID = runtime.run(new TaskRunInput(canvas.getSchema(), request.getInputs()));
    return new BridgeRunResult(taskID, runtime.awaitResult(taskID, runTimeoutMs));
  }

  public void registerComponent(ComponentDefinition component) {
    componentRegistry.register(component);
  }

  public List<ComponentDefinition> listComponents(String category) {
    return componentRegistry.list(category);
  }

  public List<ComponentDefinition> listComponents(String category, String bizType) {
    return componentRegistry.list(category, bizType);
  }

  private void registerDebugEndpoints() {
    runtime.registerDebugEndpoint(RuntimeConstants.API_ENDPOINT_COMPONENTS, RuntimeConstants.HTTP_GET,
        new DebugHttpHandler() {
          @Override
          public Object handle(DebugHttpRequest request) {
            return listComponents(request.getQuery().get(RuntimeApiFields.CATEGORY),
                request.getQuery().get(RuntimeApiFields.BIZ_TYPE));
          }
        });
  }

  public void shutdown() {
    runtime.shutdown();
  }

  public static class Builder {
    private WorkflowRuntime runtime;
    private CanvasRepository canvasRepository;
    private ComponentRegistry componentRegistry;
    private long runTimeoutMs;
    private final List<NodeExecutor> executors = new ArrayList<NodeExecutor>();
    private final List<ComponentDefinition> components = new ArrayList<ComponentDefinition>();

    public Builder runtime(WorkflowRuntime runtime) {
      this.runtime = runtime;
      return this;
    }

    public Builder canvasRepository(CanvasRepository canvasRepository) {
      this.canvasRepository = canvasRepository;
      return this;
    }

    public Builder componentRegistry(ComponentRegistry componentRegistry) {
      this.componentRegistry = componentRegistry;
      return this;
    }

    public Builder runTimeoutMs(long runTimeoutMs) {
      this.runTimeoutMs = runTimeoutMs;
      return this;
    }

    public Builder registerExecutor(NodeExecutor executor) {
      if (executor != null) {
        this.executors.add(executor);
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

    public Builder registerComponent(ComponentDefinition component) {
      if (component != null) {
        this.components.add(component);
      }
      return this;
    }

    public Builder registerComponents(Collection<ComponentDefinition> components) {
      if (components != null) {
        for (ComponentDefinition component : components) {
          registerComponent(component);
        }
      }
      return this;
    }

    public Builder registerExtension(ComponentExtension extension) {
      if (extension != null) {
        registerComponent(extension.definition());
        registerExecutor(extension.executor());
      }
      return this;
    }

    public Builder registerExtensions(Collection<? extends ComponentExtension> extensions) {
      if (extensions != null) {
        for (ComponentExtension extension : extensions) {
          registerExtension(extension);
        }
      }
      return this;
    }

    public FlowRuntimeBridge build() {
      return new FlowRuntimeBridge(this);
    }
  }
}
