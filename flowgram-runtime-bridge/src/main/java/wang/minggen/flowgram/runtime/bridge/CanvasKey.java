package wang.minggen.flowgram.runtime.bridge;

import lombok.Value;

@Value
class CanvasKey {
  String bizType;
  String bizId;

  static CanvasKey of(String bizType, String bizId) {
    return new CanvasKey(bizType, bizId);
  }
}
