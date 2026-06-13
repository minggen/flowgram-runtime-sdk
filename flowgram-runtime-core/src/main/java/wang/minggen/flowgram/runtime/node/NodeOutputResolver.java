package wang.minggen.flowgram.runtime.node;

import wang.minggen.flowgram.runtime.schema.FlowGramNodeDataAdapter;
import wang.minggen.flowgram.runtime.schema.JsonSchema;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 节点执行契约的核心类型。
 */
public class NodeOutputResolver {
  private NodeOutputResolver() {
  }

  @SuppressWarnings("unchecked")
  public static Map<String, Object> applyDeclaredOutputs(Map<String, Object> nodeData, Map<String, Object> fallback) {
    Map<String, Object> outputs = new LinkedHashMap<String, Object>(fallback);
    Object schema = nodeData.get("outputs");
    if (schema instanceof JsonSchema) {
      Map<String, JsonSchema> properties = ((JsonSchema) schema).getProperties();
      if (properties == null) {
        return outputs;
      }
      for (Map.Entry<String, JsonSchema> entry : properties.entrySet()) {
        putDefault(outputs, entry.getKey(), entry.getValue().getDefaultValue());
      }
      return outputs;
    }
    Object properties = FlowGramNodeDataAdapter.read(nodeData, "outputs.properties");
    if (properties instanceof Map) {
      for (Map.Entry<?, ?> entry : ((Map<?, ?>) properties).entrySet()) {
        if (entry.getValue() instanceof Map) {
          Map<String, Object> property = (Map<String, Object>) entry.getValue();
          Object defaultValue = property.containsKey("default")
              ? property.get("default")
              : property.get("defaultValue");
          putDefault(outputs, String.valueOf(entry.getKey()), defaultValue);
        }
      }
    }
    return outputs;
  }

  private static void putDefault(Map<String, Object> outputs, String key, Object defaultValue) {
    if (!outputs.containsKey(key) && defaultValue != null) {
      outputs.put(key, defaultValue);
    }
  }
}
