package wang.minggen.flowgram.runtime.schema;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * FlowGram 画布 Schema 的核心类型。
 */
@Data
public class WorkflowSchema {
  private List<WorkflowNodeSchema> nodes = new ArrayList<WorkflowNodeSchema>();
  private List<WorkflowEdgeSchema> edges = new ArrayList<WorkflowEdgeSchema>();
  private List<WorkflowGroupSchema> groups = new ArrayList<WorkflowGroupSchema>();
  private JsonSchema globalVariable;
  private final Map<String, Object> unknown = new LinkedHashMap<String, Object>();

  @JsonAnySetter
  public void setUnknown(String key, Object value) {
    this.unknown.put(key, value);
  }

  @JsonAnyGetter
  public Map<String, Object> getUnknown() {
    return unknown;
  }
}
