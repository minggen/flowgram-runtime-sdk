package wang.minggen.flowgram.runtime.bridge;

import lombok.Value;

/**
 * 前后端桥接层的核心类型。
 */
@Value
class CanvasKey {
  String bizType;
  String bizId;

  static CanvasKey of(String bizType, String bizId) {
    return new CanvasKey(bizType, bizId);
  }
}
