package wang.minggen.flowgram.runtime.bridge;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 前后端桥接层的核心类型。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CanvasVersion {
  private String bizType;
  private String bizId;
  private String version;
  private long createdAt;
  private BridgeCanvas canvas;
}
