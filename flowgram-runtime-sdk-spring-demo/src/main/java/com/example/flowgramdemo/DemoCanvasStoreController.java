package com.example.flowgramdemo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class DemoCanvasStoreController {
  private final FileCanvasRepository repository;

  public DemoCanvasStoreController(FileCanvasRepository repository) {
    this.repository = repository;
  }

  @GetMapping("/demo/canvas-store")
  public Map<String, Object> canvasStore() {
    Map<String, Object> response = new LinkedHashMap<String, Object>();
    response.put("repository", repository.getClass().getName());
    response.put("type", "file");
    response.put("root", repository.getRoot().toAbsolutePath().toString());
    response.put("canvasCount", repository.canvasCount());
    response.put("loadCount", repository.getLoadCount());
    response.put("saveCount", repository.getSaveCount());
    return response;
  }
}
