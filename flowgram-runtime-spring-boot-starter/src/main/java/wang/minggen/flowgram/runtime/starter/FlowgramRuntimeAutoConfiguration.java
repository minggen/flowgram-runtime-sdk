package wang.minggen.flowgram.runtime.starter;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import wang.minggen.flowgram.runtime.api.WorkflowExecutionOptions;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.api.store.FlowgramStore;
import wang.minggen.flowgram.runtime.api.store.MemoryFlowgramStore;
import wang.minggen.flowgram.runtime.bridge.CanvasRepository;
import wang.minggen.flowgram.runtime.bridge.ComponentDefinition;
import wang.minggen.flowgram.runtime.bridge.ComponentRegistry;
import wang.minggen.flowgram.runtime.bridge.FlowRuntimeBridge;
import wang.minggen.flowgram.runtime.bridge.InMemoryCanvasRepository;
import wang.minggen.flowgram.runtime.node.NodeExecutor;

import java.util.List;

@AutoConfiguration
@ConditionalOnClass(WorkflowRuntime.class)
@EnableConfigurationProperties(FlowgramRuntimeProperties.class)
public class FlowgramRuntimeAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  public FlowgramStore flowgramStore() {
    return new MemoryFlowgramStore();
  }

  @Bean
  @ConditionalOnMissingBean
  public CanvasRepository canvasRepository() {
    return new InMemoryCanvasRepository();
  }

  @Bean
  @ConditionalOnMissingBean
  public ComponentRegistry componentRegistry(ObjectProvider<List<ComponentDefinition>> componentsProvider) {
    ComponentRegistry registry = new ComponentRegistry();
    List<ComponentDefinition> components = componentsProvider.getIfAvailable();
    if (components != null) {
      registry.registerAll(components);
    }
    return registry;
  }

  @Bean(destroyMethod = "shutdown")
  @ConditionalOnMissingBean
  public WorkflowRuntime workflowRuntime(FlowgramStore store,
                                         FlowgramRuntimeProperties properties,
                                         ObjectProvider<List<NodeExecutor>> executorsProvider) {
    FlowgramRuntimeProperties.Runtime runtime = properties.getRuntime();
    WorkflowRuntime.Builder builder = WorkflowRuntime.builder()
        .store(store)
        .maxExecutionSteps(runtime.getMaxExecutionSteps())
        .scriptCacheSize(runtime.getScriptCacheSize())
        .executionOptions(WorkflowExecutionOptions.builder()
            .defaultNodeTimeoutMs(runtime.getDefaultNodeTimeoutMs())
            .build())
        .debugServerEnabled(properties.getSecurity().isDebugServerEnabled())
        .debugServerHost(properties.getSecurity().getDebugServerHost())
        .debugServerPort(properties.getSecurity().getDebugServerPort())
        .debugServerContextPath(properties.getSecurity().getDebugServerContextPath())
        .debugServerAwaitTimeoutMs(properties.getSecurity().getDebugServerAwaitTimeoutMs());
    List<NodeExecutor> executors = executorsProvider.getIfAvailable();
    if (executors != null) {
      builder.registerExecutors(executors);
    }
    return builder.build();
  }

  @Bean(destroyMethod = "shutdown")
  @ConditionalOnMissingBean
  public FlowRuntimeBridge flowRuntimeBridge(WorkflowRuntime runtime,
                                             CanvasRepository canvasRepository,
                                             ComponentRegistry componentRegistry,
                                             FlowgramRuntimeProperties properties) {
    return FlowRuntimeBridge.builder()
        .runtime(runtime)
        .canvasRepository(canvasRepository)
        .componentRegistry(componentRegistry)
        .runTimeoutMs(properties.getRuntime().getRunTimeoutMs())
        .build();
  }

  @Bean
  @ConditionalOnMissingBean
  public FlowgramRuntimeController flowgramRuntimeController(FlowRuntimeBridge bridge, WorkflowRuntime runtime) {
    return new FlowgramRuntimeController(bridge, runtime);
  }
}
