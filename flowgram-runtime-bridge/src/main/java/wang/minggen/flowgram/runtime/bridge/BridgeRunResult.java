package wang.minggen.flowgram.runtime.bridge;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 前后端桥接层的响应结果对象。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BridgeRunResult {
  private String taskID;
  private Map<String, Object> outputs;
}
