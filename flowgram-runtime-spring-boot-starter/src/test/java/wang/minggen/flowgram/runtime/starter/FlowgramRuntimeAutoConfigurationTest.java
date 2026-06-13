package wang.minggen.flowgram.runtime.starter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import wang.minggen.flowgram.runtime.api.TaskRunInput;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.bridge.CanvasRepository;
import wang.minggen.flowgram.runtime.bridge.ComponentDefinition;
import wang.minggen.flowgram.runtime.bridge.ComponentExtension;
import wang.minggen.flowgram.runtime.bridge.ComponentRegistry;
import wang.minggen.flowgram.runtime.bridge.FlowRuntimeBridge;
import wang.minggen.flowgram.runtime.bridge.InMemoryCanvasRepository;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import wang.minggen.flowgram.runtime.store.MemoryRuntimeStore;
import wang.minggen.flowgram.runtime.store.RuntimeStore;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class FlowgramRuntimeAutoConfigurationTest {
  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(FlowgramRuntimeAutoConfiguration.class));

  @Test
  void createsDefaultMemoryRuntimeBeans() {
    contextRunner.run(context -> {
      assertThat(context).hasSingleBean(RuntimeStore.class);
      assertThat(context).hasSingleBean(CanvasRepository.class);
      assertThat(context).hasSingleBean(ComponentRegistry.class);
      assertThat(context).hasSingleBean(WorkflowRuntime.class);
      assertThat(context).hasSingleBean(FlowRuntimeBridge.class);
      assertThat(context).hasSingleBean(FlowgramRuntimeController.class);
      assertThat(context).hasSingleBean(FlowgramEditorIndexController.class);
      assertThat(context.getBean(RuntimeStore.class)).isInstanceOf(MemoryRuntimeStore.class);
      assertThat(context.getBean(CanvasRepository.class)).isInstanceOf(InMemoryCanvasRepository.class);
    });
  }

  @Test
  void forwardsConfiguredEditorPathToEmbeddedIndex() {
    contextRunner
        .withPropertyValues("flowgram.editor.path=/designer")
        .run(context -> assertThat(context.getBean(FlowgramEditorIndexController.class).index())
            .isEqualTo("forward:/designer/index.html"));
  }

  @Test
  void allowsHostBeansToOverrideStoreAndCanvasRepository() {
    MemoryRuntimeStore store = new MemoryRuntimeStore();
    CanvasRepository repository = new InMemoryCanvasRepository();

    contextRunner
        .withBean(RuntimeStore.class, () -> store)
        .withBean(CanvasRepository.class, () -> repository)
        .run(context -> {
          assertThat(context.getBean(RuntimeStore.class)).isSameAs(store);
          assertThat(context.getBean(CanvasRepository.class)).isSameAs(repository);
        });
  }

  @Test
  void registersComponentExtensionsAsDefinitionsAndExecutors() {
    contextRunner
        .withBean(ComponentExtension.class, UppercaseExtension::new)
        .run(context -> {
          ComponentRegistry registry = context.getBean(ComponentRegistry.class);
          assertThat(registry.list("biz")).extracting("type").containsExactly("uppercase");

          WorkflowRuntime runtime = context.getBean(WorkflowRuntime.class);
          String taskID = runtime.run(new TaskRunInput(schema(), singleton("name", "ada")));
          assertThat(runtime.awaitResult(taskID, 1000L)).containsEntry("name", "ADA");
        });
  }

  private static WorkflowSchema schema() {
    WorkflowNodeSchema start = node("start_0", "start");
    WorkflowNodeSchema uppercase = node("uppercase_0", "uppercase");
    WorkflowNodeSchema end = node("end_0", "end");
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(start, uppercase, end));
    schema.setEdges(Arrays.asList(edge("start_0", "uppercase_0"), edge("uppercase_0", "end_0")));
    return schema;
  }

  private static WorkflowEdgeSchema edge(String source, String target) {
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID(source);
    edge.setTargetNodeID(target);
    return edge;
  }

  private static WorkflowNodeSchema node(String id, String type) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    node.setData(new LinkedHashMap<String, Object>());
    return node;
  }

  private static Map<String, Object> singleton(String key, Object value) {
    Map<String, Object> map = new LinkedHashMap<String, Object>();
    map.put(key, value);
    return map;
  }

  private static class UppercaseExtension implements ComponentExtension {
    @Override
    public ComponentDefinition definition() {
      return ComponentDefinition.builder()
          .type("uppercase")
          .category("biz")
          .title("Uppercase")
          .description("Business node")
          .build();
    }

    @Override
    public NodeExecutor executor() {
      return new UppercaseExecutor();
    }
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
