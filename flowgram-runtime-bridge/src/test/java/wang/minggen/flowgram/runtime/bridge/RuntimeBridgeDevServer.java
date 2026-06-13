package wang.minggen.flowgram.runtime.bridge;

import wang.minggen.flowgram.runtime.api.WorkflowRuntime;

/**
 * 本地调试入口，用于开发期间手动启动运行时服务。
 */
public final class RuntimeBridgeDevServer {

  private RuntimeBridgeDevServer() {
  }

  public static void main(String[] args) throws Exception {
    FlowRuntimeProperties properties = new FlowRuntimeProperties();
    properties.setDebugServerEnabled(true);
    properties.setDebugServerHost("127.0.0.1");
    properties.setDebugServerPort(4000);
    properties.setDebugServerContextPath("/api/runtime");

    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .debugServerEnabled(properties.isDebugServerEnabled())
        .debugServerHost(properties.getDebugServerHost())
        .debugServerPort(properties.getDebugServerPort())
        .debugServerContextPath(properties.getDebugServerContextPath())
        .debugServerAwaitTimeoutMs(properties.getDebugServerAwaitTimeoutMs())
        .build();

    FlowRuntimeBridge bridge = FlowRuntimeBridge.builder()
        .runtime(runtime)
        .runTimeoutMs(properties.getRunTimeoutMs())
        .build();
    Runtime.getRuntime().addShutdownHook(new Thread(runtime::shutdown));

    System.out.println("Runtime bridge dev server started: http://127.0.0.1:4000/api/runtime");
    System.out.println("Embedded flow editor page: http://127.0.0.1:4000/flow?type=edit&bizType=demo&bizId=demo");
    System.out.println("Spring Boot static mapping: " + FlowRuntimeStaticResourceMapping.flowEditor().getClasspathLocation());
    System.out.println("Bridge ready: " + bridge.listComponents(null).size() + " registered components");
    Thread.currentThread().join();
  }
}
