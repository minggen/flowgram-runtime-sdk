package wang.minggen.flowgram.runtime.bridge;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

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
