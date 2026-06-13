package wang.minggen.flowgram.runtime.starter;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.core.RuntimeDefaults;

/**
 * Spring Boot Starter 自动配置的配置项。
 */
@Data
@ConfigurationProperties(prefix = "flowgram")
public class FlowgramRuntimeProperties {
  private final Editor editor = new Editor();
  private final Runtime runtime = new Runtime();
  private final Store store = new Store();
  private final Security security = new Security();
  private final Api api = new Api();

  @Data
  public static class Editor {
    private boolean enabled = true;
    private String path = "/flow";
  }

  @Data
  public static class Runtime {
    private long runTimeoutMs = RuntimeConstants.DEFAULT_AWAIT_TIMEOUT_MS;
    private int maxExecutionSteps = RuntimeConstants.DEFAULT_MAX_EXECUTION_STEPS;
    private int scriptCacheSize = RuntimeConstants.DEFAULT_SCRIPT_CACHE_SIZE;
    private long defaultNodeTimeoutMs;
  }

  @Data
  public static class Store {
    private String type = "memory";
    private int maxTasks = RuntimeDefaults.TASK_MAX_SIZE;
  }

  @Data
  public static class Security {
    private boolean debugServerEnabled;
    private String debugServerHost = RuntimeConstants.LOCALHOST;
    private int debugServerPort = RuntimeConstants.DEFAULT_DEBUG_SERVER_PORT;
    private String debugServerContextPath = RuntimeConstants.API_RUNTIME_CONTEXT;
    private long debugServerAwaitTimeoutMs = RuntimeConstants.DEFAULT_AWAIT_TIMEOUT_MS;
  }

  @Data
  public static class Api {
    private String basePath = "/flowgram/api";
  }
}
