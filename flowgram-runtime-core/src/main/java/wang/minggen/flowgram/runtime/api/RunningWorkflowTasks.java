package wang.minggen.flowgram.runtime.api;

import wang.minggen.flowgram.runtime.store.TtlMemoryCache;
import wang.minggen.flowgram.runtime.store.CacheEvictionGuard;
import wang.minggen.flowgram.runtime.store.CacheOptions;

import java.time.Duration;

/**
 * 当前 JVM 内正在运行的工作流任务索引，不作为外部存储扩展点。
 */
class RunningWorkflowTasks {
  private final TtlMemoryCache<String, WorkflowTask> tasks;
  private final TaskRetentionOptions retention;

  RunningWorkflowTasks(TaskRetentionOptions options) {
    this.retention = options == null ? TaskRetentionOptions.defaults() : options;
    this.tasks = new TtlMemoryCache<String, WorkflowTask>(
        CacheOptions.builder()
            .defaultTtl(this.retention.getSucceededTtl())
            .maxSize(this.retention.getMaxTasks())
            .refreshTtlOnAccess(false)
            .build(),
        new CacheEvictionGuard<WorkflowTask>() {
          @Override
          public boolean evictable(WorkflowTask value) {
            return value != null && (value.terminated()
                || value.runningTimedOut(RunningWorkflowTasks.this.retention.getRunningTimeout()));
          }
        });
  }

  void put(WorkflowTask task) {
    if (task != null) {
      tasks.put(task.getId(), task, task.terminated() ? retention.ttlFor(task) : retention.getRunningTimeout());
    }
  }

  void put(WorkflowTask task, Duration ttl) {
    if (task != null) {
      tasks.put(task.getId(), task, ttl);
    }
  }

  WorkflowTask get(String taskID) {
    WorkflowTask task = tasks.get(taskID);
    if (task != null) {
      task.access();
    }
    return task;
  }

  void clear() {
    tasks.clear();
  }
}
