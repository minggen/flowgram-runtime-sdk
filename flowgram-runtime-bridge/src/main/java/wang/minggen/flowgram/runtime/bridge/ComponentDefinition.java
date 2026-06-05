package wang.minggen.flowgram.runtime.bridge;

import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.Map;

@Value
@Builder
public class ComponentDefinition {
  String type;
  String category;
  String title;
  String description;
  Map<String, Object> config;

  public Map<String, Object> getConfig() {
    return config == null ? Collections.<String, Object>emptyMap() : config;
  }
}
