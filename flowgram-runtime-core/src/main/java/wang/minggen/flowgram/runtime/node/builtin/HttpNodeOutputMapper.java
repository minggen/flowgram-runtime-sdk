package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.util.Maps;
import wang.minggen.flowgram.runtime.util.Numbers;

import java.util.Collections;
import java.util.Map;

/**
 * 内置节点执行器的核心类型。
 */
class HttpNodeOutputMapper {

  Map<String, Object> outputs(ExecutionContext context, Map<String, Object> request, Map<String, Object> response,
                              Object preProcessResult, Object postProcessResult) {
    Map<String, Object> normalizedResponse = Maps.copy(response);
    Map<String, Object> postOutputs = Collections.emptyMap();
    if (postProcessResult instanceof Map) {
      Map<String, Object> postResultMap = Maps.cast(postProcessResult);
      Object responseValue = postResultMap.get(HttpNodeConstants.OUTPUT_RESPONSE);
      if (responseValue instanceof Map) {
        normalizedResponse = Maps.cast(responseValue);
      } else {
        normalizedResponse.putAll(postResultMap);
      }
      Object outputsValue = postResultMap.get(HttpNodeConstants.OUTPUTS);
      if (outputsValue instanceof Map) {
        postOutputs = Maps.cast(outputsValue);
      }
    }

    int status = Numbers.toInt(normalizedResponse.get(HttpNodeConstants.OUTPUT_STATUS_CODE), 0);
    Map<String, Object> outputs = Maps.copy(context.getInputs());
    outputs.put(HttpNodeConstants.OUTPUT_STATUS, status);
    outputs.put(HttpNodeConstants.OUTPUT_STATUS_CODE, status);
    outputs.put(RuntimeConstants.DATA_BODY, normalizedResponse.get(RuntimeConstants.DATA_BODY));
    outputs.put(RuntimeConstants.DATA_HEADERS, normalizedResponse.get(RuntimeConstants.DATA_HEADERS));
    outputs.put(HttpNodeConstants.OUTPUT_REQUEST, request);
    outputs.put(HttpNodeConstants.OUTPUT_RESPONSE, normalizedResponse);
    outputs.put(HttpNodeConstants.OUTPUT_PRE_PROCESS_RESULT, preProcessResult);
    outputs.put(HttpNodeConstants.OUTPUT_POST_PROCESS_RESULT, postProcessResult);
    outputs.putAll(postOutputs);
    return outputs;
  }
}
