package wang.minggen.flowgram.runtime.bridge;

import java.util.Collection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 前后端桥接层的核心类型。
 */
public class ComponentRegistry {
  private final Map<String, ComponentDefinition> components =
      new LinkedHashMap<String, ComponentDefinition>();

  public void register(ComponentDefinition component) {
    if (component != null && component.getType() != null && component.getType().length() > 0) {
      synchronized (components) {
        components.put(component.getType(), component);
      }
    }
  }

  public void registerAll(Collection<ComponentDefinition> components) {
    if (components != null) {
      for (ComponentDefinition component : components) {
        register(component);
      }
    }
  }

  public List<ComponentDefinition> list(String category) {
    return list(category, null);
  }

  public List<ComponentDefinition> list(String category, String bizType) {
    List<ComponentDefinition> result = new ArrayList<ComponentDefinition>();
    synchronized (components) {
      for (ComponentDefinition component : components.values()) {
        if (matchesCategory(component, category) && matchesBizType(component, bizType)) {
          result.add(component);
        }
      }
    }
    return result;
  }

  private boolean matchesCategory(ComponentDefinition component, String category) {
    return category == null || category.length() == 0 || category.equals(component.getCategory());
  }

  private boolean matchesBizType(ComponentDefinition component, String bizType) {
    if (bizType == null || bizType.length() == 0) {
      return true;
    }
    List<String> bizTypes = component.getBizTypes();
    return bizTypes.isEmpty() || bizTypes.contains(bizType);
  }
}
