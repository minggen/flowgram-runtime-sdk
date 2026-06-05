package wang.minggen.flowgram.runtime.bridge;

public interface CanvasRepository {

  void save(BridgeCanvas canvas);

  BridgeCanvas load(String bizType, String bizId);
}
