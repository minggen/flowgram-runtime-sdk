package wang.minggen.flowgram.runtime.schema;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * FlowGram 画布 Schema 的核心类型。
 */
@Data
public class WorkflowNodeSchema {
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private String id;
  private String type;
  private WorkflowNodeMetaSchema meta;
  private Map<String, Object> data = new LinkedHashMap<String, Object>();
  private List<WorkflowNodeSchema> blocks;
  private List<WorkflowEdgeSchema> edges;
  private final Map<String, Object> unknown = new LinkedHashMap<String, Object>();

  /**
   * 反序列化节点 data 时把 inputs/outputs 转为 JsonSchema，保留其他节点配置的原始结构。
   */
  @JsonSetter("data")
  public void setData(Map<String, Object> data) {
    this.data = new LinkedHashMap<String, Object>();
    if (data == null) {
      return;
    }
    for (Map.Entry<String, Object> entry : data.entrySet()) {
      Object value = entry.getValue();
      if (("inputs".equals(entry.getKey()) || "outputs".equals(entry.getKey())) && value != null) {
        value = OBJECT_MAPPER.convertValue(value, JsonSchema.class);
      }
      this.data.put(entry.getKey(), value);
    }
  }

  @JsonAnySetter
  public void setUnknown(String key, Object value) {
    this.unknown.put(key, value);
  }

  @JsonAnyGetter
  public Map<String, Object> getUnknown() {
    return unknown;
  }
}
