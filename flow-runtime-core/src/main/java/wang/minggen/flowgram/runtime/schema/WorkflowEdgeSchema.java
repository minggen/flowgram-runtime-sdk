package wang.minggen.flowgram.runtime.schema;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

@Data
public class WorkflowEdgeSchema {
  private String sourceNodeID;
  private String targetNodeID;

  @JsonAlias("sourcePort")
  private String sourcePortID;

  @JsonAlias("targetPort")
  private String targetPortID;
}
