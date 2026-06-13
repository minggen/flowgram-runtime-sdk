package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 内置节点执行器的节点执行实现。
 */
public class LlmNodeExecutor implements NodeExecutor {

  @Override
  public String type() {
    return RuntimeConstants.NODE_LLM;
  }

  @Override
  public ExecutionResult execute(ExecutionContext context) {
    Map<String, Object> outputs = new LinkedHashMap<String, Object>(context.getInputs());
    String outputKey = String.valueOf(context.getNodeData().containsKey(RuntimeConstants.DATA_OUTPUT_KEY)
        ? context.getNodeData().get(RuntimeConstants.DATA_OUTPUT_KEY)
        : RuntimeConstants.DEFAULT_LLM_OUTPUT_KEY);
    outputs.put(outputKey, RuntimeConstants.DEFAULT_LLM_RESPONSE);
    return new ExecutionResult(outputs);
  }
}
