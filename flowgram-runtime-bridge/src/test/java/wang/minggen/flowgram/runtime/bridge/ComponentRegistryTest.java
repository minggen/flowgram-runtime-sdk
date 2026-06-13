package wang.minggen.flowgram.runtime.bridge;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class ComponentRegistryTest {

  @Test
  void registerReplacesExistingComponentWithSameType() {
    ComponentRegistry registry = new ComponentRegistry();

    registry.register(ComponentDefinition.builder()
        .type("http")
        .category("base")
        .title("HTTP")
        .version("1.0.0")
        .build());
    registry.register(ComponentDefinition.builder()
        .type("http")
        .category("base")
        .title("HTTP 请求")
        .version("1.1.0")
        .build());

    assertThat(registry.list(null))
        .hasSize(1)
        .first()
        .extracting(ComponentDefinition::getTitle, ComponentDefinition::getVersion)
        .containsExactly("HTTP 请求", "1.1.0");
  }

  @Test
  void listFiltersByCategoryAndBizTypeWhileKeepingPublicComponents() {
    ComponentRegistry registry = new ComponentRegistry();
    registry.register(ComponentDefinition.builder()
        .type("http")
        .category("base")
        .title("HTTP 请求")
        .build());
    registry.register(ComponentDefinition.builder()
        .type("crmLead")
        .category("biz")
        .title("CRM 线索")
        .bizTypes(Arrays.asList("crm"))
        .build());
    registry.register(ComponentDefinition.builder()
        .type("erpOrder")
        .category("biz")
        .title("ERP 订单")
        .bizTypes(Arrays.asList("erp"))
        .build());

    assertThat(registry.list("biz", "crm"))
        .extracting(ComponentDefinition::getType)
        .containsExactly("crmLead");
    assertThat(registry.list(null, "crm"))
        .extracting(ComponentDefinition::getType)
        .containsExactly("http", "crmLead");
  }

  @Test
  void componentDefinitionCarriesExtendedFrontendRuntimePortsAndPermissionMaps() {
    Map<String, Object> frontend = map("registryType", "form");
    Map<String, Object> runtime = map("executorType", "http");
    Map<String, Object> ports = map("inputs", Arrays.asList("url"));
    Map<String, Object> permission = map("roles", Arrays.asList("admin"));

    ComponentDefinition component = ComponentDefinition.builder()
        .type("http")
        .category("base")
        .title("HTTP 请求")
        .frontend(frontend)
        .runtime(runtime)
        .ports(ports)
        .permission(permission)
        .build();

    assertThat(component.getFrontend()).containsEntry("registryType", "form");
    assertThat(component.getRuntime()).containsEntry("executorType", "http");
    assertThat(component.getPorts()).containsEntry("inputs", Arrays.asList("url"));
    assertThat(component.getPermission()).containsEntry("roles", Arrays.asList("admin"));
    assertThat(ComponentDefinition.builder().type("empty").build().getFrontend()).isEmpty();
  }

  private Map<String, Object> map(String key, Object value) {
    Map<String, Object> map = new LinkedHashMap<String, Object>();
    map.put(key, value);
    return map;
  }
}
