package wang.minggen.flowgram.runtime.schema;

import wang.minggen.flowgram.runtime.core.FlowValueFields;
import wang.minggen.flowgram.runtime.domain.state.VariableValue;
import wang.minggen.flowgram.runtime.domain.state.WorkflowState;
import wang.minggen.flowgram.runtime.expression.ExpressionContext;
import wang.minggen.flowgram.runtime.expression.ExpressionService;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * FlowGram 画布 Schema 的核心类型。
 */
public final class FlowGramNodeDataAdapter {

  private FlowGramNodeDataAdapter() {
  }

  public static Object read(Map<String, Object> data, String path) {
    Object current = data;
    for (String part : path.split("\\.")) {
      if (!(current instanceof Map)) {
        return null;
      }
      current = ((Map<?, ?>) current).get(part);
    }
    return current;
  }

  public static String readString(Map<String, Object> data, String path) {
    Object value = read(data, path);
    return value == null ? null : String.valueOf(value);
  }

  public static int readInt(Map<String, Object> data, String path, int defaultValue) {
    Object value = read(data, path);
    if (value instanceof Number) {
      return ((Number) value).intValue();
    }
    if (value != null) {
      try {
        return Integer.parseInt(String.valueOf(value));
      } catch (NumberFormatException ignored) {
        return defaultValue;
      }
    }
    return defaultValue;
  }

  public static Object resolveFlowValue(Object value, Map<String, Object> inputs,
                                        WorkflowState state, ExpressionService expressionService) {
    if (!(value instanceof Map)) {
      return value;
    }
    Map<?, ?> flowValue = (Map<?, ?>) value;
    Object type = flowValue.get(FlowValueFields.TYPE);
    if (FlowValueFields.CONSTANT.equals(type)) {
      return flowValue.get(FlowValueFields.CONTENT);
    }
    if (FlowValueFields.REF.equals(type)) {
      return resolveRef(flowValue.get(FlowValueFields.CONTENT), inputs, state);
    }
    if (FlowValueFields.TEMPLATE.equals(type)) {
      Object content = flowValue.get(FlowValueFields.CONTENT);
      return content == null ? null : expressionService.renderTemplate(String.valueOf(content),
          new ExpressionContext(inputs, state));
    }
    if (FlowValueFields.EXPRESSION.equals(type)) {
      Object content = flowValue.get(FlowValueFields.CONTENT);
      return content == null ? null : expressionService.evaluate(String.valueOf(content),
          new ExpressionContext(inputs, state));
    }
    return value;
  }

  public static Map<String, Object> resolveInputsValues(Object values, Map<String, Object> inputs,
                                                        WorkflowState state, ExpressionService expressionService) {
    Map<String, Object> result = new LinkedHashMap<String, Object>();
    if (!(values instanceof Map)) {
      return result;
    }
    Map<?, ?> map = (Map<?, ?>) values;
    for (Map.Entry<?, ?> entry : map.entrySet()) {
      if (entry.getValue() != null) {
        result.put(String.valueOf(entry.getKey()), resolveFlowValue(entry.getValue(), inputs, state, expressionService));
      }
    }
    return result;
  }

  @SuppressWarnings("unchecked")
  public static Map<String, Object> resolveObjectSource(Map<String, Object> data, String sourcePath,
                                                        String valuesPath, Map<String, Object> inputs,
                                                        WorkflowState state, ExpressionService expressionService) {
    Object source = read(data, sourcePath);
    if (source instanceof Map && FlowValueFields.REF.equals(((Map<?, ?>) source).get("mode"))) {
      Object ref = ((Map<?, ?>) source).get(FlowValueFields.REF);
      Object value = resolveFlowValue(ref, inputs, state, expressionService);
      if (value == null) {
        return new LinkedHashMap<String, Object>();
      }
      if (!(value instanceof Map)) {
        throw new IllegalArgumentException(sourcePath + ".ref must resolve to an object");
      }
      return new LinkedHashMap<String, Object>((Map<String, Object>) value);
    }
    return resolveInputsValues(read(data, valuesPath), inputs, state, expressionService);
  }

  public static Object resolveRef(Object refContent, Map<String, Object> inputs, WorkflowState state) {
    if (!(refContent instanceof List)) {
      return null;
    }
    List<?> raw = (List<?>) refContent;
    if (state != null) {
      List<String> ref = new ArrayList<String>();
      for (Object part : raw) {
        ref.add(String.valueOf(part));
      }
      VariableValue value = state.resolveRef(ref);
      if (value != null) {
        return value.getValue();
      }
    }
    if (raw.isEmpty()) {
      return null;
    }
    Object current = inputs;
    int start = raw.size() > 1 && FlowValueFields.INPUT.equals(String.valueOf(raw.get(0))) ? 1 : 0;
    for (int index = start; index < raw.size(); index++) {
      if (!(current instanceof Map)) {
        return null;
      }
      current = ((Map<?, ?>) current).get(String.valueOf(raw.get(index)));
    }
    return current;
  }
}
