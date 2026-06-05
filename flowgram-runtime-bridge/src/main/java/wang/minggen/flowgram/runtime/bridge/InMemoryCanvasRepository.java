package wang.minggen.flowgram.runtime.bridge;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryCanvasRepository implements CanvasRepository {
  private final Map<String, BridgeCanvas> canvases = new ConcurrentHashMap<String, BridgeCanvas>();

  @Override
  public void save(BridgeCanvas canvas) {
    canvases.put(key(canvas.getBizType(), canvas.getBizId()), canvas);
  }

  @Override
  public BridgeCanvas load(String bizType, String bizId) {
    return canvases.get(key(bizType, bizId));
  }

  private String key(String bizType, String bizId) {
    return String.valueOf(bizType) + ":" + String.valueOf(bizId);
  }
}
