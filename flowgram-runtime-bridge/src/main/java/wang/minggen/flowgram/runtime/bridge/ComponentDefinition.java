package wang.minggen.flowgram.runtime.bridge;

import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 前后端桥接层的核心类型。
 */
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

  /**
   * 标签列表默认为空列表，便于前端直接遍历。
   */
  public List<String> getTags() {
    return tags == null ? Collections.<String>emptyList() : tags;
  }

  /**
   * 业务类型列表默认为空列表，避免组件扩展未声明时出现空指针。
   */
  public List<String> getBizTypes() {
    return bizTypes == null ? Collections.<String>emptyList() : bizTypes;
  }

  /**
   * 组件配置默认为空 Map，保留前端组件协议的可选字段语义。
   */
  public Map<String, Object> getConfig() {
    return config == null ? Collections.<String, Object>emptyMap() : config;
  }

  /**
   * 前端配置默认为空 Map，便于序列化到桥接响应。
   */
  public Map<String, Object> getFrontend() {
    return frontend == null ? Collections.<String, Object>emptyMap() : frontend;
  }

  /**
   * 运行时配置默认为空 Map，便于执行端读取扩展参数。
   */
  public Map<String, Object> getRuntime() {
    return runtime == null ? Collections.<String, Object>emptyMap() : runtime;
  }

  /**
   * 端口配置默认为空 Map，避免组件无端口描述时影响桥接响应。
   */
  public Map<String, Object> getPorts() {
    return ports == null ? Collections.<String, Object>emptyMap() : ports;
  }

  /**
   * 权限配置默认为空 Map，保留协议字段但不强制组件声明权限。
   */
  public Map<String, Object> getPermission() {
    return permission == null ? Collections.<String, Object>emptyMap() : permission;
  }
}
