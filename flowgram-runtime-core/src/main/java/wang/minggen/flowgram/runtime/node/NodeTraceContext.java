package wang.minggen.flowgram.runtime.node;

import lombok.Value;

/**
 * 节点执行契约的核心类型。
 */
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
