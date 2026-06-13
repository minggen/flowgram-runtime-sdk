package wang.minggen.flowgram.runtime.node.builtin;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class ApacheRuntimeHttpClientSecurityTest {

  @Test
  void rejectsLocalhostByDefault() {
    ApacheRuntimeHttpClient client = new ApacheRuntimeHttpClient();

    assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
      @Override
      public void call() throws Throwable {
        client.execute(request("http://localhost:8080/health"));
      }
    }).hasMessageContaining("HTTP 节点禁止访问不安全地址: localhost");
  }

  @Test
  void rejectsLoopbackAddressByDefault() {
    ApacheRuntimeHttpClient client = new ApacheRuntimeHttpClient();

    assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
      @Override
      public void call() throws Throwable {
        client.execute(request("http://127.0.0.1:8080/health"));
      }
    }).hasMessageContaining("HTTP 节点禁止访问不安全地址: 127.0.0.1");
  }

  @Test
  void rejectsCloudMetadataAddressByDefault() {
    ApacheRuntimeHttpClient client = new ApacheRuntimeHttpClient();

    assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
      @Override
      public void call() throws Throwable {
        client.execute(request("http://169.254.169.254/latest/meta-data"));
      }
    }).hasMessageContaining("HTTP 节点禁止访问不安全地址: 169.254.169.254");
  }

  @Test
  void rejectsUnsupportedSchemes() {
    ApacheRuntimeHttpClient client = new ApacheRuntimeHttpClient();

    assertThatThrownBy(new org.assertj.core.api.ThrowableAssert.ThrowingCallable() {
      @Override
      public void call() throws Throwable {
        client.execute(request("file:///etc/passwd"));
      }
    }).hasMessageContaining("HTTP 节点仅支持 http/https URL");
  }

  private HttpRequestData request(String url) throws Exception {
    return new HttpRequestData("GET", new URI(url), Collections.<String, Object>emptyMap(),
        Collections.<String, Object>emptyMap(), null, 1000, 0);
  }
}
