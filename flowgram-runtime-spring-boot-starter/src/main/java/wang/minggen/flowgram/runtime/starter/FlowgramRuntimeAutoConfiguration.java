package wang.minggen.flowgram.runtime.starter;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import wang.minggen.flowgram.runtime.api.WorkflowExecutionOptions;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.bridge.CanvasRepository;
import wang.minggen.flowgram.runtime.bridge.ComponentDefinition;
import wang.minggen.flowgram.runtime.bridge.ComponentExtension;
import wang.minggen.flowgram.runtime.bridge.ComponentRegistry;
import wang.minggen.flowgram.runtime.bridge.FlowRuntimeBridge;
import wang.minggen.flowgram.runtime.bridge.InMemoryCanvasRepository;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.store.MemoryRuntimeStore;
import wang.minggen.flowgram.runtime.store.RuntimeStore;

import java.util.List;

/**
 * Spring Boot Starter 自动配置的核心类型。
 */
@AutoConfiguration
@ConditionalOnClass(WorkflowRuntime.class)
@EnableConfigurationProperties(FlowgramRuntimeProperties.class)
public class FlowgramRuntimeAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  public RuntimeStore runtimeStore() {
    return new MemoryRuntimeStore();
  }

  @Bean
  @ConditionalOnMissingBean
  public CanvasRepository canvasRepository() {
    return new InMemoryCanvasRepository();
  }

  @Bean
  @ConditionalOnMissingBean
  public ComponentRegistry componentRegistry(ObjectProvider<List<ComponentDefinition>> componentsProvider,
                                             ObjectProvider<List<ComponentExtension>> extensionsProvider) {
    ComponentRegistry registry = new ComponentRegistry();
    List<ComponentDefinition> components = componentsProvider.getIfAvailable();
    if (components != null) {
      registry.registerAll(components);
    }
    List<ComponentExtension> extensions = extensionsProvider.getIfAvailable();
    if (extensions != null) {
      for (ComponentExtension extension : extensions) {
        registry.register(extension.definition());
      }
    }
    return registry;
  }

  @Bean(destroyMethod = "shutdown")
  @ConditionalOnMissingBean
  public WorkflowRuntime workflowRuntime(RuntimeStore store,
                                         FlowgramRuntimeProperties properties,
                                         ObjectProvider<List<NodeExecutor>> executorsProvider,
                                         ObjectProvider<List<ComponentExtension>> extensionsProvider) {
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
    List<ComponentExtension> extensions = extensionsProvider.getIfAvailable();
    if (extensions != null) {
      for (ComponentExtension extension : extensions) {
        builder.registerExecutor(extension.executor());
      }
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

  @Bean
  @ConditionalOnMissingBean
  public FlowgramEmbeddedRuntimeController flowgramEmbeddedRuntimeController(WorkflowRuntime runtime,
                                                                            FlowRuntimeBridge bridge) {
    return new FlowgramEmbeddedRuntimeController(runtime, bridge, new com.fasterxml.jackson.databind.ObjectMapper());
  }

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnProperty(prefix = "flowgram.editor", name = "enabled", havingValue = "true", matchIfMissing = true)
  public FlowgramEditorIndexController flowgramEditorIndexController(FlowgramRuntimeProperties properties) {
    return new FlowgramEditorIndexController(properties);
  }
}
