package wang.minggen.flowgram.runtime.bridge;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;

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

  public String getPathPattern() {
    return pathPattern;
  }

  public String getClasspathLocation() {
    return classpathLocation;
  }

  public String getIndexPath() {
    return indexPath;
  }

  public String getIndexResourcePath() {
    return indexResourcePath;
  }
}
