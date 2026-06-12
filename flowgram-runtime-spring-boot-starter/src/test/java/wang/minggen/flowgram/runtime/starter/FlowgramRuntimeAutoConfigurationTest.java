package wang.minggen.flowgram.runtime.starter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.api.store.FlowgramStore;
import wang.minggen.flowgram.runtime.api.store.MemoryFlowgramStore;
import wang.minggen.flowgram.runtime.bridge.CanvasRepository;
import wang.minggen.flowgram.runtime.bridge.ComponentRegistry;
import wang.minggen.flowgram.runtime.bridge.FlowRuntimeBridge;
import wang.minggen.flowgram.runtime.bridge.InMemoryCanvasRepository;

import static org.assertj.core.api.Assertions.assertThat;

class FlowgramRuntimeAutoConfigurationTest {
  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(FlowgramRuntimeAutoConfiguration.class));

  @Test
  void createsDefaultMemoryRuntimeBeans() {
    contextRunner.run(context -> {
      assertThat(context).hasSingleBean(FlowgramStore.class);
      assertThat(context).hasSingleBean(CanvasRepository.class);
      assertThat(context).hasSingleBean(ComponentRegistry.class);
      assertThat(context).hasSingleBean(WorkflowRuntime.class);
      assertThat(context).hasSingleBean(FlowRuntimeBridge.class);
      assertThat(context).hasSingleBean(FlowgramRuntimeController.class);
      assertThat(context.getBean(FlowgramStore.class)).isInstanceOf(MemoryFlowgramStore.class);
      assertThat(context.getBean(CanvasRepository.class)).isInstanceOf(InMemoryCanvasRepository.class);
    });
  }

  @Test
  void allowsHostBeansToOverrideStoreAndCanvasRepository() {
    MemoryFlowgramStore store = new MemoryFlowgramStore();
    CanvasRepository repository = new InMemoryCanvasRepository();

    contextRunner
        .withBean(FlowgramStore.class, () -> store)
        .withBean(CanvasRepository.class, () -> repository)
        .run(context -> {
          assertThat(context.getBean(FlowgramStore.class)).isSameAs(store);
          assertThat(context.getBean(CanvasRepository.class)).isSameAs(repository);
        });
  }
}
