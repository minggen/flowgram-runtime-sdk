package wang.minggen.flowgram.runtime.bridge;

import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Value
@Builder
public class ComponentDefinition {
  String type;
  String version;
  String category;
  String title;
  String description;
  String icon;
  List<String> tags;
  List<String> bizTypes;
  Map<String, Object> config;

  public List<String> getTags() {
    return tags == null ? Collections.<String>emptyList() : tags;
  }

  public List<String> getBizTypes() {
    return bizTypes == null ? Collections.<String>emptyList() : bizTypes;
  }

  public Map<String, Object> getConfig() {
    return config == null ? Collections.<String, Object>emptyMap() : config;
  }
}
