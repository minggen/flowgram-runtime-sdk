package wang.minggen.flowgram.runtime.domain.state;

import wang.minggen.flowgram.runtime.schema.JsonSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 工作流变量状态模型的核心类型。
 */
public class WorkflowState {
  private static final Pattern TEMPLATE_REF = Pattern.compile("\\{\\{([^}]+)}}");

  private final Map<String, Map<String, VariableValue>> variables =
      new LinkedHashMap<String, Map<String, VariableValue>>();

  public void init(WorkflowSchema schema) {
    if (schema != null && schema.getGlobalVariable() != null) {
      JsonSchema global = schema.getGlobalVariable();
      if (global.getProperties() != null) {
        for (Map.Entry<String, JsonSchema> entry : global.getProperties().entrySet()) {
          JsonSchema property = entry.getValue();
          setVariable("global", entry.getKey(), property.getDefaultValue(), property.getType(), null);
        }
      }
    }
  }

  public synchronized void setVariable(String nodeID, String key, Object value, String type, String itemsType) {
    Map<String, VariableValue> nodeVariables = variables.get(nodeID);
    if (nodeVariables == null) {
      nodeVariables = new LinkedHashMap<String, VariableValue>();
      variables.put(nodeID, nodeVariables);
    }
    nodeVariables.put(key, new VariableValue(value, type, itemsType));
  }

  public synchronized VariableValue resolveRef(List<String> ref) {
    if (ref == null || ref.size() < 2) {
      return null;
    }
    Map<String, VariableValue> nodeVariables = variables.get(ref.get(0));
    if (nodeVariables == null) {
      return null;
    }
    VariableValue value = nodeVariables.get(ref.get(1));
    if (value == null || ref.size() == 2) {
      return value;
    }
    Object nested = value.getValue();
    for (int index = 2; index < ref.size(); index++) {
      if (!(nested instanceof Map)) {
        return null;
      }
      nested = ((Map<?, ?>) nested).get(ref.get(index));
    }
    return new VariableValue(nested, value.getType(), value.getItemsType());
  }

  public synchronized String resolveTemplate(String template) {
    if (template == null) {
      return null;
    }
    Matcher matcher = TEMPLATE_REF.matcher(template);
    StringBuffer result = new StringBuffer();
    while (matcher.find()) {
      String[] parts = matcher.group(1).trim().split("\\.");
      java.util.List<String> ref = java.util.Arrays.asList(parts);
      VariableValue value = resolveRef(ref);
      matcher.appendReplacement(result, Matcher.quoteReplacement(value == null ? "" : String.valueOf(value.getValue())));
    }
    matcher.appendTail(result);
    return result.toString();
  }

  public synchronized Map<String, Map<String, Object>> snapshot() {
    Map<String, Map<String, Object>> snapshot = new LinkedHashMap<String, Map<String, Object>>();
    for (Map.Entry<String, Map<String, VariableValue>> nodeEntry : variables.entrySet()) {
      Map<String, Object> values = new LinkedHashMap<String, Object>();
      for (Map.Entry<String, VariableValue> valueEntry : nodeEntry.getValue().entrySet()) {
        values.put(valueEntry.getKey(), valueEntry.getValue().getValue());
      }
      snapshot.put(nodeEntry.getKey(), values);
    }
    return snapshot;
  }

  public synchronized WorkflowState copy() {
    WorkflowState copy = new WorkflowState();
    for (Map.Entry<String, Map<String, VariableValue>> nodeEntry : variables.entrySet()) {
      Map<String, VariableValue> nodeVariables = new LinkedHashMap<String, VariableValue>();
      for (Map.Entry<String, VariableValue> valueEntry : nodeEntry.getValue().entrySet()) {
        VariableValue value = valueEntry.getValue();
        nodeVariables.put(valueEntry.getKey(), new VariableValue(value.getValue(),
            value.getType(), value.getItemsType()));
      }
      copy.variables.put(nodeEntry.getKey(), nodeVariables);
    }
    return copy;
  }

  public synchronized void mergeFrom(WorkflowState source, boolean failOnConflict) {
    if (source == null) {
      return;
    }
    Map<String, Map<String, VariableValue>> sourceVariables = source.copyVariables();
    for (Map.Entry<String, Map<String, VariableValue>> nodeEntry : sourceVariables.entrySet()) {
      Map<String, VariableValue> targetVariables = variables.get(nodeEntry.getKey());
      if (targetVariables == null) {
        variables.put(nodeEntry.getKey(), nodeEntry.getValue());
        continue;
      }
      for (Map.Entry<String, VariableValue> valueEntry : nodeEntry.getValue().entrySet()) {
        VariableValue existing = targetVariables.get(valueEntry.getKey());
        VariableValue incoming = valueEntry.getValue();
        if (failOnConflict && existing != null && !Objects.equals(existing.getValue(), incoming.getValue())) {
          throw new IllegalStateException("State merge conflict: " + nodeEntry.getKey() + "." + valueEntry.getKey());
        }
        targetVariables.put(valueEntry.getKey(), incoming);
      }
    }
  }

  private synchronized Map<String, Map<String, VariableValue>> copyVariables() {
    Map<String, Map<String, VariableValue>> copied = new LinkedHashMap<String, Map<String, VariableValue>>();
    for (Map.Entry<String, Map<String, VariableValue>> nodeEntry : variables.entrySet()) {
      Map<String, VariableValue> nodeVariables = new LinkedHashMap<String, VariableValue>();
      for (Map.Entry<String, VariableValue> valueEntry : nodeEntry.getValue().entrySet()) {
        VariableValue value = valueEntry.getValue();
        nodeVariables.put(valueEntry.getKey(), new VariableValue(value.getValue(),
            value.getType(), value.getItemsType()));
      }
      copied.put(nodeEntry.getKey(), nodeVariables);
    }
    return copied;
  }
}
