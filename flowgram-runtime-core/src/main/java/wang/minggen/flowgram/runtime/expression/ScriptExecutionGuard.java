package wang.minggen.flowgram.runtime.expression;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

/**
 * FlowGram Runtime 的核心类型。
 */
class ScriptExecutionGuard {
  private static final Pattern OBVIOUS_UNBOUNDED_LOOP =
      Pattern.compile("(while\\s*\\(\\s*true\\s*\\)|for\\s*\\(\\s*;\\s*;\\s*\\))");

  private final ScriptExecutionOptions options;

  ScriptExecutionGuard(ScriptExecutionOptions options) {
    this.options = options == null ? ScriptExecutionOptions.defaults() : options;
  }

  <T> T execute(String script, Callable<T> callable) {
    validate(script);
    if (OBVIOUS_UNBOUNDED_LOOP.matcher(script).find()) {
      throw timeoutFailure();
    }
    long timeoutMs = options.getTimeoutMs();
    if (timeoutMs <= 0L) {
      try {
        return callable.call();
      } catch (RuntimeException exception) {
        throw exception;
      } catch (Exception exception) {
        throw new IllegalStateException("Script execution failed", exception);
      }
    }
    ExecutorService executor = Executors.newSingleThreadExecutor(new ThreadFactory() {
      @Override
      public Thread newThread(Runnable runnable) {
        Thread thread = new Thread(runnable, "flowgram-script-guard");
        thread.setDaemon(true);
        return thread;
      }
    });
    Future<T> future = executor.submit(callable);
    try {
      return future.get(timeoutMs, TimeUnit.MILLISECONDS);
    } catch (TimeoutException exception) {
      future.cancel(true);
      throw timeoutFailure();
    } catch (ExecutionException exception) {
      Throwable cause = exception.getCause();
      if (cause instanceof RuntimeException) {
        throw (RuntimeException) cause;
      }
      throw new IllegalStateException("Script execution failed", cause);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Script execution interrupted", exception);
    } finally {
      executor.shutdownNow();
    }
  }

  private void validate(String script) {
    if (script == null) {
      return;
    }
    for (String token : options.getForbiddenTokens()) {
      if (token != null && token.length() > 0 && script.contains(token)) {
        throw new IllegalArgumentException("Script contains forbidden token: " + token.trim());
      }
    }
  }

  private IllegalStateException timeoutFailure() {
    return new IllegalStateException("Script execution timed out after " + options.getTimeoutMs() + "ms");
  }
}
