package wang.minggen.flowgram.runtime.server;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 调试 HTTP 服务的核心类型。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DebugServerInfo {
  private boolean enabled;
  private String host;
  private int port;
}
