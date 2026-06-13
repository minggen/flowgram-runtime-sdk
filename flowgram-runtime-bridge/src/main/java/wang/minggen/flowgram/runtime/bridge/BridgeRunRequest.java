package wang.minggen.flowgram.runtime.bridge;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 前后端桥接层的请求对象。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BridgeRunRequest {
  private String bizType;
  private String bizId;
  private Map<String, Object> inputs;
}
