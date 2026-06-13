package wang.minggen.flowgram.runtime.node.builtin;

import java.io.Closeable;
import java.io.IOException;
import java.util.Map;

/**
 * 内置节点执行器的扩展契约。
 */
public interface RuntimeHttpClient extends Closeable {
  Map<String, Object> execute(HttpRequestData request) throws IOException;
}
