package wang.minggen.flowgram.runtime.api.store;

import java.util.Map;

public interface TaskStore {
  void createTask(FlowgramTaskRecord task);

  FlowgramTaskRecord task(String taskID);

  void updateTaskStatus(String taskID, FlowgramTaskStatus status, Map<String, Object> outputs,
                        String errorMessage);
}
