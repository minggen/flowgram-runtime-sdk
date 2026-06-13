package com.example.flowgramdemo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class DemoRuntimeStoreController {
  private final DemoMemoryRuntimeStore runtimeStore;

  public DemoRuntimeStoreController(DemoMemoryRuntimeStore runtimeStore) {
    this.runtimeStore = runtimeStore;
  }

  @GetMapping("/demo/runtime-store")
  public Map<String, Object> runtimeStore() {
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put("store", runtimeStore.getClass().getName());
    response.put("type", "memory");
    response.put("valueWriteCount", runtimeStore.getValueWriteCount());
    response.put("listAppendCount", runtimeStore.getListAppendCount());
    return response;
  }
}
