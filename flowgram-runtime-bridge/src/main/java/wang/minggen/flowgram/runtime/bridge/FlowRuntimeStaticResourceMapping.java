package wang.minggen.flowgram.runtime.bridge;

import lombok.Getter;
import wang.minggen.flowgram.runtime.core.RuntimeConstants;

/**
 * 前后端桥接层的核心类型。
 */
@Getter
public class FlowRuntimeStaticResourceMapping {
  private final String pathPattern;
  private final String classpathLocation;
  private final String indexPath;
  private final String indexResourcePath;

  public FlowRuntimeStaticResourceMapping(String pathPattern, String classpathLocation, String indexPath,
                                          String indexResourcePath) {
    this.pathPattern = pathPattern;
    this.classpathLocation = classpathLocation;
    this.indexPath = indexPath;
    this.indexResourcePath = indexResourcePath;
  }

  public static FlowRuntimeStaticResourceMapping flowEditor() {
    return new FlowRuntimeStaticResourceMapping(
        RuntimeConstants.FLOW_EDITOR_PATH + "/**",
        "classpath:/" + RuntimeConstants.FLOW_EDITOR_RESOURCE_ROOT + "/",
        RuntimeConstants.FLOW_EDITOR_PATH,
        "classpath:/" + RuntimeConstants.FLOW_EDITOR_RESOURCE_ROOT + "/" + RuntimeConstants.FLOW_EDITOR_INDEX);
  }
}
