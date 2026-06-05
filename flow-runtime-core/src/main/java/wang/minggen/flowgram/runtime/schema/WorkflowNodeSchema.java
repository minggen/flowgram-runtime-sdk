package wang.minggen.flowgram.runtime.schema;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class WorkflowNodeSchema {
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private String id;
  private String type;
  private WorkflowNodeMetaSchema meta;
  private Map<String, Object> data = new LinkedHashMap<String, Object>();
  private List<WorkflowNodeSchema> blocks;
  private List<WorkflowEdgeSchema> edges;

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
}
