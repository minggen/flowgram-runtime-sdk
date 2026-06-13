package wang.minggen.flowgram.runtime.bridge;

import lombok.Data;
import wang.minggen.flowgram.runtime.core.RuntimeConstants;

/**
 * 前后端桥接层的配置项。
 */
@Data
public class FlowRuntimeProperties {
  private long runTimeoutMs = RuntimeConstants.DEFAULT_AWAIT_TIMEOUT_MS;
  private boolean debugServerEnabled;
  private String debugServerHost = RuntimeConstants.LOCALHOST;
  private int debugServerPort = RuntimeConstants.DEFAULT_DEBUG_SERVER_PORT;
  private String debugServerContextPath = RuntimeConstants.API_RUNTIME_CONTEXT;
  private long debugServerAwaitTimeoutMs = RuntimeConstants.DEFAULT_AWAIT_TIMEOUT_MS;
  private int maxExecutionSteps = RuntimeConstants.DEFAULT_MAX_EXECUTION_STEPS;
  private int scriptCacheSize = RuntimeConstants.DEFAULT_SCRIPT_CACHE_SIZE;
}
