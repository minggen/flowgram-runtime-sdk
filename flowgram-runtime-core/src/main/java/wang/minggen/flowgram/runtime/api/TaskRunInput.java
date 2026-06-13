package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.schema.WorkflowSchema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Map;

/**
 * 工作流运行时 API 的核心类型。
 */
@Data
@AllArgsConstructor
public class TaskRunInput {
  private WorkflowSchema schema;
  private Map<String, Object> inputs;
}
