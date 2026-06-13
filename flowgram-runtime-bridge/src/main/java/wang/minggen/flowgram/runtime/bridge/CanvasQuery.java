package wang.minggen.flowgram.runtime.bridge;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 前后端桥接层的核心类型。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CanvasQuery {
  private String bizType;
  private String bizId;
  private String name;
}
