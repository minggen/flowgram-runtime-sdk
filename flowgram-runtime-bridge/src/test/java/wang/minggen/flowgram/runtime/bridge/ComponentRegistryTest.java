package wang.minggen.flowgram.runtime.bridge;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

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
}
