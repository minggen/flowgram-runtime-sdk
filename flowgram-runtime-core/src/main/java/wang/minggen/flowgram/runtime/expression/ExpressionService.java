package wang.minggen.flowgram.runtime.expression;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import org.ssssssss.script.MagicScript;
import org.ssssssss.script.MagicScriptContext;
import org.ssssssss.script.MagicScriptEngine;
import org.ssssssss.script.MagicScriptEngineFactory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 表达式执行上下文的核心类型。
 */
public class ExpressionService {
  private static final Pattern TEMPLATE_REF = Pattern.compile("\\{\\{([^}]+)}}");

  private final int maxCacheSize;
  private final Map<String, MagicScript> scripts = new LinkedHashMap<String, MagicScript>();
  private final ScriptExecutionGuard guard;

  public ExpressionService(int maxCacheSize) {
    this(maxCacheSize, ScriptExecutionOptions.defaults());
  }

  public ExpressionService(int maxCacheSize, ScriptExecutionOptions options) {
    this.maxCacheSize = maxCacheSize;
    this.guard = new ScriptExecutionGuard(options);
  }

  public Object evaluate(final String expression, final ExpressionContext context) {
    if (expression == null) {
      return null;
    }
    return guard.execute(expression, new Callable<Object>() {
      @Override
      public Object call() {
        return script(expression).execute(new MagicScriptContext(variables(context)));
      }
    });
  }

  public Object resolveValue(Object value, ExpressionContext context) {
    if (!(value instanceof String)) {
      return value;
    }
    return renderTemplate((String) value, context);
  }

  public String renderTemplate(String template, ExpressionContext context) {
    if (template == null) {
      return null;
    }
    Matcher matcher = TEMPLATE_REF.matcher(template);
    StringBuffer result = new StringBuffer();
    while (matcher.find()) {
      Object value = readPath(variables(context), matcher.group(1).trim());
      matcher.appendReplacement(result, Matcher.quoteReplacement(value == null ? "" : String.valueOf(value)));
    }
    matcher.appendTail(result);
    return result.toString();
  }

  public int cachedScriptCount() {
    synchronized (scripts) {
      return scripts.size();
    }
  }

  private MagicScript script(String expression) {
    if (maxCacheSize <= 0) {
      return compile(expression);
    }
    synchronized (scripts) {
      MagicScript cached = scripts.get(expression);
      if (cached != null) {
        return cached;
      }
      MagicScript compiled = compile(expression);
      if (scripts.size() >= maxCacheSize) {
        String eldest = scripts.keySet().iterator().next();
        scripts.remove(eldest);
      }
      scripts.put(expression, compiled);
      return compiled;
    }
  }

  private MagicScript compile(String expression) {
    return MagicScript.create(expression, new MagicScriptEngine(new MagicScriptEngineFactory()));
  }

  private Map<String, Object> variables(ExpressionContext context) {
    Map<String, Object> variables = new LinkedHashMap<String, Object>();
    Map<String, Object> inputs = context == null ? new LinkedHashMap<String, Object>() : context.getInputs();
    variables.put("inputs", inputs);
    variables.put("input", inputs);
    variables.putAll(inputs);
    if (context != null && context.getState() != null) {
      Map<String, Map<String, Object>> snapshot = context.getState().snapshot();
      variables.put("state", snapshot);
      for (Map.Entry<String, Map<String, Object>> entry : snapshot.entrySet()) {
        variables.put(entry.getKey(), entry.getValue());
      }
      Map<String, Object> global = snapshot.get(RuntimeConstants.NODE_GLOBAL);
      if (global != null) {
        variables.put(RuntimeConstants.NODE_GLOBAL, global);
      }
    }
    return variables;
  }

  private Object readPath(Map<String, Object> variables, String path) {
    Object value = variables;
    for (String part : path.split("\\.")) {
      if (!(value instanceof Map)) {
        return null;
      }
      value = ((Map<?, ?>) value).get(part);
    }
    return value;
  }
}
