package wang.minggen.flowgram.runtime.bridge;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryCanvasRepository implements CanvasRepository {
  private final Map<CanvasKey, BridgeCanvas> canvases = new ConcurrentHashMap<CanvasKey, BridgeCanvas>();

  @Override
  public void save(BridgeCanvas canvas) {
    canvases.put(CanvasKey.of(canvas.getBizType(), canvas.getBizId()), canvas);
  }

  @Override
  public BridgeCanvas load(String bizType, String bizId) {
    return canvases.get(CanvasKey.of(bizType, bizId));
  }
}
