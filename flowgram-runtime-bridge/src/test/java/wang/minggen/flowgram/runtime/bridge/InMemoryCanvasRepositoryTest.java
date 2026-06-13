package wang.minggen.flowgram.runtime.bridge;

import org.junit.jupiter.api.Test;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class InMemoryCanvasRepositoryTest {

  @Test
  void listsDeletesAndLoadsCanvasVersions() {
    InMemoryCanvasRepository repository = new InMemoryCanvasRepository();
    BridgeCanvas first = new BridgeCanvas("crm", "lead-flow", schema());
    first.setName("Lead Flow");
    first.setUpdatedBy("alice");
    repository.save(first);

    BridgeCanvas second = new BridgeCanvas("crm", "lead-flow", schema());
    second.setName("Lead Flow v2");
    second.setUpdatedBy("bob");
    repository.save(second);
    repository.save(new BridgeCanvas("erp", "order-flow", schema()));

    List<BridgeCanvas> crmCanvases = repository.list(CanvasQuery.builder().bizType("crm").build());
    assertThat(crmCanvases)
        .extracting(BridgeCanvas::getBizId)
        .containsExactly("lead-flow");
    assertThat(crmCanvases.get(0).getName()).isEqualTo("Lead Flow v2");

    assertThat(repository.history("crm", "lead-flow"))
        .extracting(CanvasVersion::getVersion)
        .containsExactly("1", "2");
    assertThat(repository.loadVersion("crm", "lead-flow", "1").getUpdatedBy()).isEqualTo("alice");
    assertThat(repository.load("crm", "lead-flow").getVersion()).isEqualTo("2");

    assertThat(repository.delete("crm", "lead-flow")).isTrue();
    assertThat(repository.load("crm", "lead-flow")).isNull();
    assertThat(repository.history("crm", "lead-flow")).isEmpty();
  }

  private WorkflowSchema schema() {
    return new WorkflowSchema();
  }
}
