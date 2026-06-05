package wang.minggen.flowgram.runtime.domain.state;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class VariableValue {
  private Object value;
  private String type;
  private String itemsType;
}
