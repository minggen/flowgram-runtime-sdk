package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.expression.ExpressionContext;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.util.Jsons;
import wang.minggen.flowgram.runtime.util.Maps;
import wang.minggen.flowgram.runtime.util.Strings;

import java.util.Map;

/**
 * 内置节点执行器的核心类型。
 */
class HttpScriptProcessor {

  Object preProcess(HttpNodeConfig config, ExecutionContext context, ExpressionService expressionService,
                    Map<String, Object> request) {
    return runScript(config.getPreProcessScript(), context, expressionService,
        scriptInputs(context, request, null));
  }

  Object postProcess(HttpNodeConfig config, ExecutionContext context, ExpressionService expressionService,
                     Map<String, Object> request, Map<String, Object> response) {
    return runScript(config.getPostProcessScript(), context, expressionService,
        scriptInputs(context, request, response));
  }

  private Object runScript(String script, ExecutionContext context, ExpressionService expressionService,
                           Map<String, Object> variables) {
    if (Strings.isBlank(script)) {
      return null;
    }
    return expressionService.evaluate(script, new ExpressionContext(variables, context.getState()));
  }

  private Map<String, Object> scriptInputs(ExecutionContext context, Map<String, Object> request,
                                           Map<String, Object> response) {
    Map<String, Object> variables = Maps.copy(context.getInputs());
    variables.put(HttpNodeConstants.OUTPUT_REQUEST, request);
    variables.put(RuntimeConstants.DATA_HEADERS, request == null ? null : request.get(RuntimeConstants.DATA_HEADERS));
    variables.put("params", request == null ? null : request.get("params"));
    variables.put(RuntimeConstants.DATA_BODY, request == null ? null : request.get(RuntimeConstants.DATA_BODY));
    if (response != null) {
      variables.put(HttpNodeConstants.OUTPUT_RESPONSE, response);
      variables.put(HttpNodeConstants.OUTPUT_STATUS, response.get(HttpNodeConstants.OUTPUT_STATUS));
      variables.put(HttpNodeConstants.OUTPUT_STATUS_CODE, response.get(HttpNodeConstants.OUTPUT_STATUS_CODE));
      variables.put("responseBody", response.get(RuntimeConstants.DATA_BODY));
      variables.put("responseHeaders", response.get(RuntimeConstants.DATA_HEADERS));
      variables.put("responseJson", parseJsonObject(response.get(RuntimeConstants.DATA_BODY)));
    }
    return variables;
  }

  private Object parseJsonObject(Object value) {
    if (value == null) {
      return null;
    }
    try {
      return Jsons.mapper().readValue(String.valueOf(value), Object.class);
    } catch (Exception ignored) {
      return null;
    }
  }
}
