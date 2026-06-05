package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Map;

@Data
@AllArgsConstructor
public class NodeRunInput {
  private WorkflowSchema schema;
  private String nodeID;
  private Map<String, Object> inputs;
}
