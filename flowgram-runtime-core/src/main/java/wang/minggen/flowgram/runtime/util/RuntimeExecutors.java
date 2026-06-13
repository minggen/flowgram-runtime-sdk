package wang.minggen.flowgram.runtime.util;

import wang.minggen.flowgram.runtime.core.RuntimeDefaults;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 运行时通用工具的核心类型。
 */
public final class RuntimeExecutors {

  private RuntimeExecutors() {
  }

  public static ExecutorService bounded(String name, int corePoolSize, int maxPoolSize, int queueCapacity) {
    int core = Math.max(1, corePoolSize);
    int max = Math.max(core, maxPoolSize);
    int capacity = Math.max(1, queueCapacity);
    ThreadPoolExecutor executor = new ThreadPoolExecutor(
        core,
        max,
        RuntimeDefaults.THREAD_KEEP_ALIVE_SECONDS,
        TimeUnit.SECONDS,
        new LinkedBlockingQueue<Runnable>(capacity),
        threadFactory(name),
        new ThreadPoolExecutor.AbortPolicy());
    executor.allowCoreThreadTimeOut(true);
    return executor;
  }

  private static ThreadFactory threadFactory(final String name) {
    return new ThreadFactory() {
      private final AtomicInteger sequence = new AtomicInteger();

      @Override
      public Thread newThread(Runnable runnable) {
        Thread thread = new Thread(runnable, name + "-" + sequence.incrementAndGet());
        thread.setDaemon(true);
        return thread;
      }
    };
  }
}
