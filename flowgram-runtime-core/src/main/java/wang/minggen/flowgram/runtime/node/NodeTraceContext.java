package wang.minggen.flowgram.runtime.node;

import lombok.Value;

@Value
public class NodeTraceContext {
  String loopID;
  Integer loopIteration;
  Object loopItem;

  public static NodeTraceContext empty() {
    return new NodeTraceContext(null, null, null);
  }

  public static NodeTraceContext loop(String loopID, Integer loopIteration, Object loopItem) {
    return new NodeTraceContext(loopID, loopIteration, loopItem);
  }
}
