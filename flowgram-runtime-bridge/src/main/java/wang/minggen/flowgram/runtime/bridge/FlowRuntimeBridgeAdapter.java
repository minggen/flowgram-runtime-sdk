package wang.minggen.flowgram.runtime.bridge;

import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.exception.FlowRuntimeException;

import java.util.List;

public class FlowRuntimeBridgeAdapter {
  private static final String BRIDGE_ERROR = "BRIDGE_ERROR";

  private final FlowRuntimeBridge bridge;

  public FlowRuntimeBridgeAdapter(FlowRuntimeBridge bridge) {
    if (bridge == null) {
      throw new IllegalArgumentException("bridge must not be null");
    }
    this.bridge = bridge;
  }

  public static FlowRuntimeBridgeAdapter fromProperties(FlowRuntimeProperties properties) {
    FlowRuntimeProperties config = properties == null ? new FlowRuntimeProperties() : properties;
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .debugServerEnabled(config.isDebugServerEnabled())
        .debugServerHost(config.getDebugServerHost())
        .debugServerPort(config.getDebugServerPort())
        .debugServerContextPath(config.getDebugServerContextPath())
        .debugServerAwaitTimeoutMs(config.getDebugServerAwaitTimeoutMs())
        .maxExecutionSteps(config.getMaxExecutionSteps())
        .scriptCacheSize(config.getScriptCacheSize())
        .build();
    FlowRuntimeBridge bridge = FlowRuntimeBridge.builder()
        .runtime(runtime)
        .runTimeoutMs(config.getRunTimeoutMs())
        .build();
    return new FlowRuntimeBridgeAdapter(bridge);
  }

  public void registerComponent(ComponentDefinition component) {
    bridge.registerComponent(component);
  }

  public BridgeApiResponse<Void> saveCanvas(BridgeCanvas canvas) {
    try {
      bridge.saveCanvas(canvas);
      return BridgeApiResponse.success(null);
    } catch (Exception exception) {
      return failure(exception);
    }
  }

  public BridgeApiResponse<BridgeCanvas> loadCanvas(String bizType, String bizId) {
    try {
      return BridgeApiResponse.success(bridge.loadCanvas(bizType, bizId));
    } catch (Exception exception) {
      return failure(exception);
    }
  }

  public BridgeApiResponse<BridgeRunResult> runCanvas(BridgeRunRequest request) {
    try {
      return BridgeApiResponse.success(bridge.runCanvas(request));
    } catch (Exception exception) {
      return failure(exception);
    }
  }

  public BridgeApiResponse<List<ComponentDefinition>> listComponents(String category) {
    try {
      return BridgeApiResponse.success(bridge.listComponents(category));
    } catch (Exception exception) {
      return failure(exception);
    }
  }

  public BridgeApiResponse<List<ComponentDefinition>> listComponents(String category, String bizType) {
    try {
      return BridgeApiResponse.success(bridge.listComponents(category, bizType));
    } catch (Exception exception) {
      return failure(exception);
    }
  }

  private <T> BridgeApiResponse<T> failure(Exception exception) {
    String code = exception instanceof FlowRuntimeException
        ? ((FlowRuntimeException) exception).getErrorCode().name()
        : BRIDGE_ERROR;
    return BridgeApiResponse.failure(code, exception.getMessage());
  }
}
