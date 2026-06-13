package wang.minggen.flowgram.runtime.schema;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * FlowGram 画布 Schema 的核心类型。
 */
@Data
public class WorkflowEdgeSchema {
  private String sourceNodeID;
  private String targetNodeID;

  @JsonAlias("sourcePort")
  private String sourcePortID;

  @JsonAlias("targetPort")
  private String targetPortID;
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
