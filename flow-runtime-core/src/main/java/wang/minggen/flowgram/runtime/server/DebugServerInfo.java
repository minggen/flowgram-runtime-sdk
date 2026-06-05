package wang.minggen.flowgram.runtime.server;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DebugServerInfo {
  private boolean enabled;
  private String host;
  private int port;
}
