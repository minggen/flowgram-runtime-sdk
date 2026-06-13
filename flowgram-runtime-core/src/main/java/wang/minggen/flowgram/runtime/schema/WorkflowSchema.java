package wang.minggen.flowgram.runtime.schema;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * FlowGram 画布 Schema 的核心类型。
 */
@Data
public class WorkflowSchema {
  private List<WorkflowNodeSchema> nodes = new ArrayList<WorkflowNodeSchema>();
  private List<WorkflowEdgeSchema> edges = new ArrayList<WorkflowEdgeSchema>();
  private List<WorkflowGroupSchema> groups = new ArrayList<WorkflowGroupSchema>();
  private JsonSchema globalVariable;
}
