package wang.minggen.flowgram.runtime.api;

import java.time.Duration;
import java.util.Collection;

interface WorkflowTaskStore {
  void put(WorkflowTask task);

  void put(WorkflowTask task, Duration ttl);

  WorkflowTask get(String taskID);

  WorkflowTask remove(String taskID);

  Collection<WorkflowTask> values();

  void clear();
}
