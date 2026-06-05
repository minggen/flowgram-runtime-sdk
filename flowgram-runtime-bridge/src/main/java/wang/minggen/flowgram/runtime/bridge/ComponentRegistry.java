package wang.minggen.flowgram.runtime.bridge;

import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ComponentRegistry {
  private final CopyOnWriteArrayList<ComponentDefinition> components =
      new CopyOnWriteArrayList<ComponentDefinition>();

  public void register(ComponentDefinition component) {
    if (component != null) {
      components.add(component);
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
    List<ComponentDefinition> result = new ArrayList<ComponentDefinition>();
    for (ComponentDefinition component : components) {
      if (category == null || category.length() == 0 || category.equals(component.getCategory())) {
        result.add(component);
      }
    }
    return result;
  }
}
