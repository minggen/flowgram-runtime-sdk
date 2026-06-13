package wang.minggen.flowgram.runtime.starter;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Spring Boot Starter 自动配置的前端入口。
 */
@Controller
public class FlowgramEditorIndexController {
  private final FlowgramRuntimeProperties properties;

  public FlowgramEditorIndexController(FlowgramRuntimeProperties properties) {
    this.properties = properties;
  }

  @GetMapping({"${flowgram.editor.path:/flow}", "${flowgram.editor.path:/flow}/"})
  public String index() {
    return "forward:" + normalizedEditorPath() + "/index.html";
  }

  private String normalizedEditorPath() {
    String path = properties.getEditor().getPath();
    if (path == null || path.trim().length() == 0) {
      return "/flow";
    }
    String trimmed = path.trim();
    String withLeadingSlash = trimmed.startsWith("/") ? trimmed : "/" + trimmed;
    return withLeadingSlash.endsWith("/")
        ? withLeadingSlash.substring(0, withLeadingSlash.length() - 1)
        : withLeadingSlash;
  }
}
