package wang.minggen.flowgram.runtime.core;

import java.time.Duration;

/**
 * 运行时常量和字段定义的核心类型。
 */
public final class RuntimeDefaults {
  public static final int WORKER_CORE_THREADS = 4;
  public static final int WORKER_MAX_THREADS = 32;
  public static final int WORKER_QUEUE_CAPACITY = 1024;
  public static final int DEBUG_HTTP_CORE_THREADS = 4;
  public static final int DEBUG_HTTP_MAX_THREADS = 64;
  public static final int DEBUG_HTTP_QUEUE_CAPACITY = 1024;
  public static final long THREAD_KEEP_ALIVE_SECONDS = 60L;
  public static final int STATIC_RESOURCE_BUFFER_BYTES = 4096;

  public static final Duration STORE_DEFAULT_TTL = Duration.ofHours(2);
  public static final int STORE_MAX_SIZE = 1000;

  public static final Duration TASK_RUNNING_TIMEOUT = Duration.ofMinutes(30);
  public static final Duration TASK_SUCCEEDED_TTL = Duration.ofHours(2);
  public static final Duration TASK_FAILED_TTL = Duration.ofHours(6);
  public static final Duration TASK_CANCELLED_TTL = Duration.ofMinutes(30);
  public static final int TASK_MAX_SIZE = 1000;

  public static final int MAX_LOGS_PER_TASK = 1000;
  public static final int MAX_EVENTS_PER_TASK = 1000;
  public static final int MAX_SNAPSHOTS_PER_NODE = 20;
  public static final int MAX_PAYLOAD_BYTES = 64 * 1024;

  private RuntimeDefaults() {
  }
}
