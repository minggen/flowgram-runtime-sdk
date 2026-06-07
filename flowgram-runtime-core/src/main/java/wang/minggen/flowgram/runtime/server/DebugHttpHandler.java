package wang.minggen.flowgram.runtime.server;

public interface DebugHttpHandler {
  Object handle(DebugHttpRequest request) throws Exception;
}

