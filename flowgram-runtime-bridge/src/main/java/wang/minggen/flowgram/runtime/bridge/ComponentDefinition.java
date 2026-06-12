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
  Map<String, Object> frontend;
  Map<String, Object> runtime;
  Map<String, Object> ports;
  Map<String, Object> permission;

  public List<String> getTags() {
    return tags == null ? Collections.<String>emptyList() : tags;
  }

  public List<String> getBizTypes() {
    return bizTypes == null ? Collections.<String>emptyList() : bizTypes;
  }

  public Map<String, Object> getConfig() {
    return config == null ? Collections.<String, Object>emptyMap() : config;
  }

  public Map<String, Object> getFrontend() {
    return frontend == null ? Collections.<String, Object>emptyMap() : frontend;
  }

  public Map<String, Object> getRuntime() {
    return runtime == null ? Collections.<String, Object>emptyMap() : runtime;
  }

  public Map<String, Object> getPorts() {
    return ports == null ? Collections.<String, Object>emptyMap() : ports;
  }

  public Map<String, Object> getPermission() {
    return permission == null ? Collections.<String, Object>emptyMap() : permission;
  }
}
