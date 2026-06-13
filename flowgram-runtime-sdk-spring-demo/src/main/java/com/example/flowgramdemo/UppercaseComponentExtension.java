package com.example.flowgramdemo;

import org.springframework.stereotype.Component;
import wang.minggen.flowgram.runtime.bridge.ComponentDefinition;
import wang.minggen.flowgram.runtime.bridge.ComponentExtension;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class UppercaseComponentExtension implements ComponentExtension {

  @Override
  public ComponentDefinition definition() {
    return ComponentDefinition.builder()
        .type("uppercase")
        .category("demo")
        .title("Uppercase")
        .description("Convert the input name to uppercase.")
        .bizTypes(Arrays.asList("demo"))
        .build();
  }

  @Override
  public NodeExecutor executor() {
    return new UppercaseExecutor();
  }

  private static class UppercaseExecutor implements NodeExecutor {
    @Override
    public String type() {
      return "uppercase";
    }

    @Override
    public ExecutionResult execute(ExecutionContext context) {
      Map<String, Object> outputs = new LinkedHashMap<String, Object>();
      outputs.put("name", String.valueOf(context.getInputs().get("name")).toUpperCase());
      return new ExecutionResult(outputs);
    }
  }
}
