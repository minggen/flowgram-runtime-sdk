package wang.minggen.flowgram.runtime.observability;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 FlowGram Runtime 对应能力的测试用例。
 */
class ExecutionTraceLimitTest {

  @Test
  void limitsLogsEventsSnapshotsAndPayloadSize() {
    ObservabilityOptions options = ObservabilityOptions.builder()
        .maxLogsPerTask(3)
        .maxEventsPerTask(3)
        .maxSnapshotsPerNode(1)
        .maxPayloadBytes(20)
        .build();
    ExecutionTrace trace = new ExecutionTrace(options);
    Map<String, Object> payload = new LinkedHashMap<String, Object>();
    payload.put("body", "abcdefghijklmnopqrstuvwxyz");

    trace.nodeStart("task-1", "node-1", "echo", payload, Collections.emptyMap());
    trace.nodeSuccess("task-1", "node-1", "echo", payload, payload);
    trace.nodeStart("task-1", "node-1", "echo", payload, Collections.emptyMap());
    trace.nodeSuccess("task-1", "node-1", "echo", payload, payload);

    assertThat(trace.logs(0L)).hasSize(3);
    assertThat(trace.events(0L)).hasSize(3);

    Map<String, Object> report = trace.report("task-1", payload, payload, true, false, null);
    Map<String, Object> reports = (Map<String, Object>) report.get("reports");
    Map<String, Object> nodeReport = (Map<String, Object>) reports.get("node-1");
    assertThat((java.util.List<?>) nodeReport.get("snapshots")).hasSize(1);
    assertThat(String.valueOf(report.get("inputs"))).contains("truncated");
  }
}
