package wang.minggen.flowgram.runtime.starter;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import wang.minggen.flowgram.runtime.api.NodeRunInput;
import wang.minggen.flowgram.runtime.api.TaskReport;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.bridge.BridgeApiResponse;
import wang.minggen.flowgram.runtime.bridge.BridgeCanvas;
import wang.minggen.flowgram.runtime.bridge.BridgeRunRequest;
import wang.minggen.flowgram.runtime.bridge.BridgeRunResult;
import wang.minggen.flowgram.runtime.bridge.CanvasQuery;
import wang.minggen.flowgram.runtime.bridge.CanvasVersion;
import wang.minggen.flowgram.runtime.bridge.ComponentDefinition;
import wang.minggen.flowgram.runtime.bridge.FlowRuntimeBridge;
import wang.minggen.flowgram.runtime.exception.FlowRuntimeException;
import wang.minggen.flowgram.runtime.observability.CanvasState;
import wang.minggen.flowgram.runtime.observability.ExecutionEvent;
import wang.minggen.flowgram.runtime.observability.ExecutionLog;

import java.util.List;
import java.util.Map;

/**
 * Spring Boot Starter 自动配置的核心类型。
 */
@RestController
@RequestMapping("${flowgram.api.base-path:/flowgram/api}")
public class FlowgramRuntimeController {
  private final FlowRuntimeBridge bridge;
  private final WorkflowRuntime runtime;

  public FlowgramRuntimeController(FlowRuntimeBridge bridge, WorkflowRuntime runtime) {
    this.bridge = bridge;
    this.runtime = runtime;
  }

  @GetMapping("/components")
  public BridgeApiResponse<List<ComponentDefinition>> components(
      @RequestParam(value = "category", required = false) String category,
      @RequestParam(value = "bizType", required = false) String bizType) {
    return BridgeApiResponse.success(bridge.listComponents(category, bizType));
  }

  @GetMapping("/canvas")
  public BridgeApiResponse<BridgeCanvas> loadCanvas(@RequestParam("bizType") String bizType,
                                                    @RequestParam("bizId") String bizId) {
    return BridgeApiResponse.success(bridge.loadCanvas(bizType, bizId));
  }

  @PostMapping("/canvas")
  public BridgeApiResponse<Void> saveCanvas(@RequestBody BridgeCanvas canvas) {
    try {
      bridge.saveCanvas(canvas);
      return BridgeApiResponse.success(null);
    } catch (Exception exception) {
      return failure(exception);
    }
  }

  @GetMapping("/canvas/list")
  public BridgeApiResponse<List<BridgeCanvas>> listCanvases(
      @RequestParam(value = "bizType", required = false) String bizType,
      @RequestParam(value = "bizId", required = false) String bizId,
      @RequestParam(value = "name", required = false) String name) {
    return BridgeApiResponse.success(bridge.listCanvases(CanvasQuery.builder()
        .bizType(bizType)
        .bizId(bizId)
        .name(name)
        .build()));
  }

  @GetMapping("/canvas/history")
  public BridgeApiResponse<List<CanvasVersion>> canvasHistory(@RequestParam("bizType") String bizType,
                                                              @RequestParam("bizId") String bizId) {
    return BridgeApiResponse.success(bridge.canvasHistory(bizType, bizId));
  }

  @GetMapping("/canvas/version")
  public BridgeApiResponse<BridgeCanvas> loadCanvasVersion(@RequestParam("bizType") String bizType,
                                                           @RequestParam("bizId") String bizId,
                                                           @RequestParam("version") String version) {
    return BridgeApiResponse.success(bridge.loadCanvasVersion(bizType, bizId, version));
  }

  @DeleteMapping("/canvas")
  public BridgeApiResponse<Boolean> deleteCanvas(@RequestParam("bizType") String bizType,
                                                 @RequestParam("bizId") String bizId) {
    return BridgeApiResponse.success(bridge.deleteCanvas(bizType, bizId));
  }

  @PostMapping("/tasks/run")
  public BridgeApiResponse<BridgeRunResult> runTask(@RequestBody BridgeRunRequest request) {
    try {
      return BridgeApiResponse.success(bridge.runCanvas(request));
    } catch (Exception exception) {
      return failure(exception);
    }
  }

  @PostMapping("/tasks/run-node")
  public BridgeApiResponse<String> runNode(@RequestBody NodeRunInput input) {
    try {
      return BridgeApiResponse.success(runtime.runNode(input));
    } catch (Exception exception) {
      return failure(exception);
    }
  }

  @PostMapping("/tasks/{taskID}/cancel")
  public BridgeApiResponse<Boolean> cancelTask(@PathVariable("taskID") String taskID) {
    return BridgeApiResponse.success(runtime.cancel(taskID));
  }

  @GetMapping("/tasks/{taskID}/result")
  public BridgeApiResponse<Map<String, Object>> taskResult(@PathVariable("taskID") String taskID) {
    try {
      return BridgeApiResponse.success(runtime.result(taskID));
    } catch (Exception exception) {
      return failure(exception);
    }
  }

  @GetMapping("/tasks/{taskID}/report")
  public BridgeApiResponse<TaskReport> taskReport(@PathVariable("taskID") String taskID,
                                                  @RequestParam(value = "sinceVersion", defaultValue = "-1")
                                                      long sinceVersion,
                                                  @RequestParam(value = "sinceSequence", defaultValue = "-1")
                                                      long sinceSequence) {
    return BridgeApiResponse.success(runtime.report(taskID, sinceVersion, sinceSequence));
  }

  @GetMapping("/tasks/{taskID}/logs")
  public BridgeApiResponse<List<ExecutionLog>> taskLogs(@PathVariable("taskID") String taskID,
                                                        @RequestParam(value = "sinceSequence", defaultValue = "-1")
                                                            long sinceSequence) {
    return BridgeApiResponse.success(runtime.logs(taskID, sinceSequence));
  }

  @GetMapping("/tasks/{taskID}/events")
  public BridgeApiResponse<List<ExecutionEvent>> taskEvents(@PathVariable("taskID") String taskID,
                                                            @RequestParam(value = "sinceSequence", defaultValue = "-1")
                                                                long sinceSequence) {
    return BridgeApiResponse.success(runtime.events(taskID, sinceSequence));
  }

  @GetMapping("/tasks/{taskID}/canvas-state")
  public BridgeApiResponse<CanvasState> taskCanvasState(@PathVariable("taskID") String taskID,
                                                        @RequestParam(value = "sinceVersion", defaultValue = "-1")
                                                            long sinceVersion) {
    return BridgeApiResponse.success(runtime.canvasState(taskID, sinceVersion));
  }

  private <T> BridgeApiResponse<T> failure(Exception exception) {
    String code = exception instanceof FlowRuntimeException
        ? ((FlowRuntimeException) exception).getErrorCode().name()
        : "BRIDGE_ERROR";
    return BridgeApiResponse.failure(code, exception.getMessage());
  }
}
