package wang.minggen.flowgram.runtime.bridge;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FlowRuntimeStaticResourceBridgeTest {

  @Test
  void exposesSpringBootClasspathStaticResourceMapping() {
    FlowRuntimeStaticResourceMapping mapping = FlowRuntimeStaticResourceMapping.flowEditor();

    assertThat(mapping.getPathPattern()).isEqualTo("/flow/**");
    assertThat(mapping.getClasspathLocation()).isEqualTo("classpath:/META-INF/resources/flow/");
    assertThat(mapping.getIndexPath()).isEqualTo("/flow");
    assertThat(mapping.getIndexResourcePath()).isEqualTo("classpath:/META-INF/resources/flow/index.html");
  }
}
