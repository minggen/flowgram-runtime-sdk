package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.expression.ExpressionContext;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.schema.FlowGramNodeDataAdapter;
import wang.minggen.flowgram.runtime.util.Jsons;
import wang.minggen.flowgram.runtime.util.Maps;
import wang.minggen.flowgram.runtime.util.Numbers;
import wang.minggen.flowgram.runtime.util.Strings;

import java.util.Map;

/**
 * 内置节点执行器的核心类型。
 */
class HttpNodeConfigParser {

  HttpNodeConfig parse(ExecutionContext context, ExpressionService expressionService) throws Exception {
    Map<String, Object> data = context.getNodeData();
    String method = method(data).toUpperCase();
    Map<String, Object> bodyConfig = Maps.getMap(data.get(RuntimeConstants.DATA_BODY));
    String bodyType = bodyType(bodyConfig);
    Map<String, Object> headers = objectFromText(readText(data, HttpNodeConstants.FIELD_HEADERS_TEXT), context,
        expressionService);
    Map<String, Object> params = objectFromText(readText(data, HttpNodeConstants.FIELD_PARAMS_TEXT), context,
        expressionService);
    Object body = body(bodyConfig, bodyType, method, context, expressionService);
    return new HttpNodeConfig(
        method,
        url(data, context, expressionService),
        headers,
        params,
        body,
        bodyType,
        FlowGramNodeDataAdapter.readInt(data, HttpNodeConstants.FIELD_TIMEOUT, 10000),
        FlowGramNodeDataAdapter.readInt(data, HttpNodeConstants.FIELD_RETRY_TIMES, 0),
        readText(data, HttpNodeConstants.FIELD_PRE_PROCESS_SCRIPT),
        readText(data, HttpNodeConstants.FIELD_POST_PROCESS_SCRIPT));
  }

  String renderText(Object configured, ExecutionContext context, ExpressionService expressionService) {
    if (configured instanceof String) {
      return expressionService.renderTemplate(String.valueOf(configured),
          new ExpressionContext(context.getInputs(), context.getState()));
    }
    Object value = FlowGramNodeDataAdapter.resolveFlowValue(configured, context.getInputs(), context.getState(),
        expressionService);
    return value == null ? null : String.valueOf(value);
  }

  private String url(Map<String, Object> data, ExecutionContext context, ExpressionService expressionService) {
    Object configured = data.containsKey(RuntimeConstants.DATA_URL)
        ? data.get(RuntimeConstants.DATA_URL)
        : FlowGramNodeDataAdapter.read(data, HttpNodeConstants.FIELD_API_URL);
    Object value = FlowGramNodeDataAdapter.resolveFlowValue(configured, context.getInputs(), context.getState(),
        expressionService);
    return value == null ? "" : String.valueOf(value);
  }

  private String method(Map<String, Object> data) {
    String method = data.containsKey(RuntimeConstants.DATA_METHOD)
        ? String.valueOf(data.get(RuntimeConstants.DATA_METHOD))
        : FlowGramNodeDataAdapter.readString(data, HttpNodeConstants.FIELD_API_METHOD);
    return Strings.defaultIfBlank(method, RuntimeConstants.DEFAULT_HTTP_METHOD);
  }

  private Object body(Map<String, Object> bodyConfig, String bodyType, String method, ExecutionContext context,
                      ExpressionService expressionService) throws Exception {
    if (HttpNodeConstants.BODY_TYPE_NONE.equals(bodyType) || !HttpRequestFactory.allowsRequestBody(method)) {
      return null;
    }
    if (HttpNodeConstants.BODY_TYPE_JSON.equals(bodyType)) {
      String value = renderText(bodyConfig.get(HttpNodeConstants.FIELD_BODY_CONTENT), context, expressionService);
      return Strings.isBlank(value) ? "{}" : value;
    }
    if (HttpNodeConstants.BODY_TYPE_RAW_TEXT.equals(bodyType)) {
      String value = renderText(bodyConfig.get(HttpNodeConstants.FIELD_BODY_CONTENT), context, expressionService);
      return value == null ? "" : value;
    }
    if (HttpNodeConstants.BODY_TYPE_FORM_URLENCODED.equals(bodyType)) {
      return HttpRequestFactory.encode(
          objectFromText(bodyConfig.get(HttpNodeConstants.FIELD_BODY_CONTENT), context, expressionService));
    }
    if (HttpNodeConstants.BODY_TYPE_FORM_DATA.equals(bodyType)) {
      return objectFromText(bodyConfig.get(HttpNodeConstants.FIELD_BODY_CONTENT), context, expressionService);
    }
    return null;
  }

  private String bodyType(Map<String, Object> bodyConfig) {
    Object bodyType = bodyConfig.get(HttpNodeConstants.FIELD_BODY_TYPE);
    return bodyType == null ? HttpNodeConstants.BODY_TYPE_NONE : String.valueOf(bodyType);
  }

  private Map<String, Object> objectFromText(Object configured, ExecutionContext context,
                                             ExpressionService expressionService) throws Exception {
    String text = renderText(configured, context, expressionService);
    if (Strings.isBlank(text)) {
      return Maps.emptyLinkedMap();
    }
    Object value = Jsons.mapper().readValue(text, Object.class);
    if (!(value instanceof Map)) {
      throw new IllegalArgumentException("HTTP 节点 JSON 配置必须是对象: " + text);
    }
    return Maps.cast(value);
  }

  private String readText(Map<String, Object> data, String path) {
    Object value = FlowGramNodeDataAdapter.read(data, path);
    if (value == null) {
      return null;
    }
    if (value instanceof Map) {
      Object content = ((Map<?, ?>) value).get(HttpNodeConstants.FIELD_BODY_CONTENT);
      return content == null ? null : String.valueOf(content);
    }
    return String.valueOf(value);
  }
}
