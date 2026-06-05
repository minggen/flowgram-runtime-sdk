package wang.minggen.flowgram.runtime.bridge;

import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BridgeCanvas {
  private String bizType;
  private String bizId;
  private WorkflowSchema schema;
}
