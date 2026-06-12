package wang.minggen.flowgram.runtime.api.store;

import java.time.Duration;
import java.util.Map;

public interface TaskStore {
  void createTask(FlowgramTaskRecord task);

  default void createTask(FlowgramTaskRecord task, Duration ttl) {
    createTask(task);
  }

  FlowgramTaskRecord task(String taskID);

  void updateTaskStatus(String taskID, FlowgramTaskStatus status, Map<String, Object> outputs,
                        String errorMessage);

  default void updateTaskStatus(String taskID, FlowgramTaskStatus status, Map<String, Object> outputs,
                                String errorMessage, Duration ttl) {
    updateTaskStatus(taskID, status, outputs, errorMessage);
  }
}
