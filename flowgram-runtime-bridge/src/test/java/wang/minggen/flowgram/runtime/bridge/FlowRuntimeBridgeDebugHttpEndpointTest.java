package wang.minggen.flowgram.runtime.bridge;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.server.DebugServerInfo;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class FlowRuntimeBridgeDebugHttpEndpointTest {
  private final ObjectMapper mapper = new ObjectMapper();

  @Test
  void bridgeExposesComponentCatalogThroughDebugHttpServer() throws Exception {
    WorkflowRuntime runtime = WorkflowRuntime.builder()
        .debugServerEnabled(true)
        .debugServerPort(0)
        .build();
    try {
      FlowRuntimeBridge.builder()
          .runtime(runtime)
          .registerComponent(component("http", "integration", "HTTP 请求", null))
          .registerComponent(component("crm-only", "biz", "CRM 专用", "crm"))
          .registerComponent(component("erp-only", "biz", "ERP 专用", "erp"))
          .build();

      DebugServerInfo info = runtime.serverInfo();
      Map<String, Object> response = get(info.getPort(), "/api/runtime/components?bizType=crm");

      assertThat(response).containsEntry("success", true);
      List<Map<String, Object>> data = (List<Map<String, Object>>) response.get("data");
      assertThat(data).extracting(item -> item.get("type")).containsExactly("http", "crm-only");
    } finally {
      runtime.shutdown();
    }
  }

  private ComponentDefinition component(String type, String category, String title, String bizType) {
    return ComponentDefinition.builder()
        .type(type)
        .category(category)
        .title(title)
        .bizTypes(bizType == null ? Collections.<String>emptyList() : Collections.singletonList(bizType))
        .build();
  }

  private Map<String, Object> get(int port, String path) throws Exception {
    HttpURLConnection connection = (HttpURLConnection) new URL("http://127.0.0.1:" + port + path).openConnection();
    connection.setRequestMethod("GET");
    assertThat(connection.getResponseCode()).isBetween(200, 299);
    InputStream input = connection.getInputStream();
    try {
      return mapper.readValue(input, new TypeReference<Map<String, Object>>() {
      });
    } finally {
      input.close();
    }
  }
}
