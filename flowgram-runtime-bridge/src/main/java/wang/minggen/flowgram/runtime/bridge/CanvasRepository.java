package wang.minggen.flowgram.runtime.bridge;

import java.util.Collections;
import java.util.List;

/**
 * 前后端桥接层的扩展契约。
 */
public interface CanvasRepository {

  void save(BridgeCanvas canvas);

  BridgeCanvas load(String bizType, String bizId);

  default List<BridgeCanvas> list(CanvasQuery query) {
    if (query == null || query.getBizType() == null || query.getBizId() == null) {
      return Collections.emptyList();
    }
    BridgeCanvas canvas = load(query.getBizType(), query.getBizId());
    return canvas == null ? Collections.<BridgeCanvas>emptyList() : Collections.singletonList(canvas);
  }

  default boolean delete(String bizType, String bizId) {
    return false;
  }

  default List<CanvasVersion> history(String bizType, String bizId) {
    BridgeCanvas canvas = load(bizType, bizId);
    if (canvas == null) {
      return Collections.emptyList();
    }
    long timestamp = canvas.getUpdatedAt() == null ? 0L : canvas.getUpdatedAt();
    return Collections.singletonList(new CanvasVersion(bizType, bizId, canvas.getVersion(), timestamp, canvas));
  }

  default BridgeCanvas loadVersion(String bizType, String bizId, String version) {
    BridgeCanvas canvas = load(bizType, bizId);
    if (canvas == null) {
      return null;
    }
    return version == null || version.equals(canvas.getVersion()) ? canvas : null;
  }
}
