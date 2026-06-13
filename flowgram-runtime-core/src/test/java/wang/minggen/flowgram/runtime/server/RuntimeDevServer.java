package wang.minggen.flowgram.runtime.server;

import wang.minggen.flowgram.runtime.api.WorkflowRuntime;

/**
 * 本地调试入口，用于开发期间手动启动运行时服务。
 */
public final class RuntimeDevServer {

  private RuntimeDevServer() {
  }

  public static void main(String[] args) throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .debugServerEnabled(true)
        .debugServerHost("127.0.0.1")
        .debugServerPort(4000)
        .debugServerContextPath("/api/runtime")
        .build();
    Runtime.getRuntime().addShutdownHook(new Thread(runtime::shutdown));
    System.out.println("Runtime dev server started: http://127.0.0.1:4000/api/runtime");
    System.out.println("Embedded flow editor page: http://127.0.0.1:4000/flow?type=edit&bizType=demo&bizId=demo");
    System.out.println("Use flowgram-editor createRuntimePlugin({ mode: 'server', serverConfig: { domain: '127.0.0.1', port: 4000, protocol: 'http' } })");
    Thread.currentThread().join();
  }
}
