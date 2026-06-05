package wang.minggen.flowgram.runtime.schema;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class JsonSchema {
  private String type;
  private Object defaultValue;
  private String title;
  private String description;
  private List<Object> enumValues;
  private Map<String, JsonSchema> properties;
  private JsonSchema additionalProperties;
  private JsonSchema items;
  private List<String> required;
  private String ref;
  private Map<String, Object> extra;
  private final Map<String, Object> unknown = new LinkedHashMap<String, Object>();

  @JsonAnySetter
  public void setUnknown(String key, Object value) {
    if ("default".equals(key)) {
      this.defaultValue = value;
    } else if ("enum".equals(key)) {
      this.enumValues = (List<Object>) value;
    } else if ("$ref".equals(key)) {
      this.ref = String.valueOf(value);
    } else {
      this.unknown.put(key, value);
    }
  }

  @JsonAnyGetter
  public Map<String, Object> getUnknown() {
    return unknown;
  }
}
