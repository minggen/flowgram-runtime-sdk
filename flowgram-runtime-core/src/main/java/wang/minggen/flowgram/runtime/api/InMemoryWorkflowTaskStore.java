package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.store.InMemoryRuntimeStore;
import wang.minggen.flowgram.runtime.store.StoreEvictionGuard;
import wang.minggen.flowgram.runtime.store.StoreOptions;

import java.time.Duration;
import java.util.Collection;

class InMemoryWorkflowTaskStore implements WorkflowTaskStore {
  private final InMemoryRuntimeStore<String, WorkflowTask> store;
  private final TaskRetentionOptions retention;

  InMemoryWorkflowTaskStore(TaskRetentionOptions options) {
    this.retention = options == null ? TaskRetentionOptions.defaults() : options;
    this.store = new InMemoryRuntimeStore<String, WorkflowTask>(
        StoreOptions.builder()
            .defaultTtl(this.retention.getSucceededTtl())
            .maxSize(this.retention.getMaxTasks())
            .refreshTtlOnAccess(false)
            .build(),
        new StoreEvictionGuard<WorkflowTask>() {
          @Override
          public boolean evictable(WorkflowTask value) {
            return value != null && (value.terminated() || value.runningTimedOut(InMemoryWorkflowTaskStore.this.retention.getRunningTimeout()));
          }
        });
  }

  @Override
  public void put(WorkflowTask task) {
    if (task != null) {
      store.put(task.getId(), task, task.terminated() ? retention.ttlFor(task) : retention.getRunningTimeout());
    }
  }

  @Override
  public void put(WorkflowTask task, Duration ttl) {
    if (task != null) {
      store.put(task.getId(), task, ttl);
    }
  }

  @Override
  public WorkflowTask get(String taskID) {
    WorkflowTask task = store.get(taskID);
    if (task != null) {
      task.access();
    }
    return task;
  }

  @Override
  public WorkflowTask remove(String taskID) {
    return store.remove(taskID);
  }

  @Override
  public Collection<WorkflowTask> values() {
    return store.values();
  }

  @Override
  public void clear() {
    store.clear();
  }
}
