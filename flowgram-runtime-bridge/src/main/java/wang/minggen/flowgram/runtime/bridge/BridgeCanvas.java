package wang.minggen.flowgram.runtime.bridge;

import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 前后端桥接层的核心类型。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BridgeCanvas {
  private String bizType;
  private String bizId;
  private String name;
  private String version;
  private String schemaVersion;
  private String editorVersion;
  private Map<String, String> componentVersions;
  private String createdBy;
  private String updatedBy;
  private Long createdAt;
  private Long updatedAt;
  private WorkflowSchema schema;

  public BridgeCanvas(String bizType, String bizId, WorkflowSchema schema) {
    this.bizType = bizType;
    this.bizId = bizId;
    this.schema = schema;
  }
}
