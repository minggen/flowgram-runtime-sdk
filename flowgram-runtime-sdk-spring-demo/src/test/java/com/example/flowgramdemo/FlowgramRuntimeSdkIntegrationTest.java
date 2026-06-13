package com.example.flowgramdemo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.server.LocalServerPort;
import wang.minggen.flowgram.runtime.api.WorkflowRuntime;
import wang.minggen.flowgram.runtime.bridge.CanvasRepository;
import wang.minggen.flowgram.runtime.bridge.FlowRuntimeBridge;
import wang.minggen.flowgram.runtime.schema.WorkflowEdgeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowNodeSchema;
import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import wang.minggen.flowgram.runtime.store.RuntimeStore;

import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FlowgramRuntimeSdkIntegrationTest {

  @LocalServerPort
  private int port;

  @Autowired
  private RuntimeStore runtimeStore;

  @Autowired
  private CanvasRepository canvasRepository;

  @Autowired
  private WorkflowRuntime workflowRuntime;

  @Autowired
  private FlowRuntimeBridge flowRuntimeBridge;

  @Autowired
  private TestRestTemplate restTemplate;

  @Test
  void starterBeansAndHttpRuntimeEndpointsWorkInExternalSpringBootApplication() {
    assertThat(runtimeStore).isInstanceOf(DemoMemoryRuntimeStore.class);
    assertThat(canvasRepository).isInstanceOf(FileCanvasRepository.class);
    assertThat(workflowRuntime).isNotNull();
    assertThat(flowRuntimeBridge).isNotNull();

    Map<String, Object> runtimeStoreInfo = get("/demo/runtime-store");
    assertThat(runtimeStoreInfo).containsEntry("store", DemoMemoryRuntimeStore.class.getName());
    assertThat(runtimeStoreInfo).containsEntry("type", "memory");
    Map<String, Object> canvasStoreInfo = get("/demo/canvas-store");
    assertThat(canvasStoreInfo).containsEntry("repository", FileCanvasRepository.class.getName());
    assertThat(canvasStoreInfo).containsEntry("type", "file");
    assertThat(canvasStoreInfo).containsKeys("loadCount", "saveCount");

    Map<String, Object> components = get("/flowgram/api/components?category=demo&bizType=demo");
    assertThat(components).containsEntry("success", true);
    assertThat(asList(components.get("data")))
        .extracting(item -> String.valueOf(asMap(item).get("type")))
        .containsExactly("uppercase");

    Map<String, Object> canvas = map(
        "bizType", "demo",
        "bizId", "flow-001",
        "name", "External Spring Boot Demo",
        "schema", workflowSchemaPayload());
    Map<String, Object> saveCanvas = post("/flowgram/api/canvas", canvas);
    assertThat(saveCanvas).containsEntry("success", true);
    assertThat(Files.exists(((FileCanvasRepository) canvasRepository).latestFile("demo", "flow-001"))).isTrue();

    Map<String, Object> listCanvas = get("/flowgram/api/canvas/list?bizType=demo");
    assertThat(listCanvas).containsEntry("success", true);
    assertThat(asList(listCanvas.get("data")))
        .extracting(item -> String.valueOf(asMap(item).get("bizId")))
        .contains("flow-001");

    Map<String, Object> runRequest = map(
        "bizType", "demo",
        "bizId", "flow-001",
        "inputs", Collections.singletonMap("name", "ada"));
    Map<String, Object> runResult = post("/flowgram/api/tasks/run", runRequest);
    assertThat(runResult).containsEntry("success", true);
    Map<String, Object> runData = asMap(runResult.get("data"));
    assertThat(asMap(runData.get("outputs"))).containsEntry("name", "ADA");

    String taskID = String.valueOf(runData.get("taskID"));
    assertThat(taskID).isNotBlank();
    assertThat(asMap(get("/flowgram/api/tasks/" + taskID + "/result").get("data")))
        .containsEntry("name", "ADA");
    assertThat(asMap(asMap(get("/flowgram/api/tasks/" + taskID + "/report").get("data")).get("workflowStatus")))
        .containsEntry("status", "succeeded");
    assertThat(asList(get("/flowgram/api/tasks/" + taskID + "/logs").get("data"))).isNotEmpty();
    assertThat(asList(get("/flowgram/api/tasks/" + taskID + "/events").get("data"))).isNotEmpty();
    assertThat(asMap(asMap(get("/flowgram/api/tasks/" + taskID + "/canvas-state").get("data")).get("nodes")))
        .isNotEmpty();

    Map<String, Object> embeddedRunRequest = new LinkedHashMap<String, Object>();
    embeddedRunRequest.put("schema", workflowSchemaPayload());
    embeddedRunRequest.put("inputs", Collections.singletonMap("name", "ada"));
    Map<String, Object> embeddedValidate = post("/flowgram/api/runtime/validate", embeddedRunRequest);
    assertThat(embeddedValidate).containsEntry("valid", true);
    Map<String, Object> embeddedRun = post("/flowgram/api/runtime/run", embeddedRunRequest);
    assertThat(embeddedRun).containsKey("taskID");
    Map<String, Object> embeddedReport = get("/flowgram/api/runtime/report?taskID=" + embeddedRun.get("taskID"));
    assertThat(asMap(embeddedReport.get("workflowStatus"))).containsEntry("status", "succeeded");
  }

  private Map<String, Object> get(String path) {
    return asMap(restTemplate.getForObject(url(path), Map.class));
  }

  private Map<String, Object> post(String path, Object request) {
    Map response = restTemplate.postForObject(url(path), request, Map.class);
    return asMap(response);
  }

  private String url(String path) {
    return "http://127.0.0.1:" + port + path;
  }

  private WorkflowSchema workflowSchemaPayload() {
    WorkflowSchema schema = new WorkflowSchema();
    schema.setNodes(Arrays.asList(node("start_0", "start"), node("uppercase_0", "uppercase"), node("end_0", "end")));
    schema.setEdges(Arrays.asList(edge("start_0", "uppercase_0"), edge("uppercase_0", "end_0")));
    return schema;
  }

  private WorkflowNodeSchema node(String id, String type) {
    WorkflowNodeSchema node = new WorkflowNodeSchema();
    node.setId(id);
    node.setType(type);
    node.setData(new LinkedHashMap<String, Object>());
    return node;
  }

  private WorkflowEdgeSchema edge(String source, String target) {
    WorkflowEdgeSchema edge = new WorkflowEdgeSchema();
    edge.setSourceNodeID(source);
    edge.setTargetNodeID(target);
    return edge;
  }

  private Map<String, Object> map(String key1, Object value1, String key2, Object value2, String key3, Object value3) {
    Map<String, Object> map = new LinkedHashMap<String, Object>();
    map.put(key1, value1);
    map.put(key2, value2);
    map.put(key3, value3);
    return map;
  }

  private Map<String, Object> map(String key1, Object value1, String key2, Object value2, String key3, Object value3,
                                  String key4, Object value4) {
    Map<String, Object> map = map(key1, value1, key2, value2, key3, value3);
    map.put(key4, value4);
    return map;
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> asMap(Object value) {
    return (Map<String, Object>) value;
  }

  @SuppressWarnings("unchecked")
  private List<Object> asList(Object value) {
    return (List<Object>) value;
  }
}
