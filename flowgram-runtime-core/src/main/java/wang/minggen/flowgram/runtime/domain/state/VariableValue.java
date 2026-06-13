package wang.minggen.flowgram.runtime.domain.state;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 工作流变量状态模型的核心类型。
 */
@Data
@AllArgsConstructor
public class VariableValue {
  private Object value;
  private String type;
  private String itemsType;
}
