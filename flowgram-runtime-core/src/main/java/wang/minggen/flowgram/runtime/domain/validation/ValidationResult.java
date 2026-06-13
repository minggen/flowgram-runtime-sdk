package wang.minggen.flowgram.runtime.domain.validation;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 工作流校验模型的响应结果对象。
 */
@Data
@AllArgsConstructor
public class ValidationResult {
  private boolean valid;
  private List<String> errors;

  public static ValidationResult valid() {
    return new ValidationResult(true, new ArrayList<String>());
  }

  public static ValidationResult invalid(List<String> errors) {
    return new ValidationResult(false, errors);
  }
}
