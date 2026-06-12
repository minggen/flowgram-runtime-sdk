package wang.minggen.flowgram.runtime.expression;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ScriptExecutionOptions {
  private static final long DEFAULT_TIMEOUT_MS = 5000L;

  private final long timeoutMs;
  private final List<String> forbiddenTokens;

  private ScriptExecutionOptions(long timeoutMs, List<String> forbiddenTokens) {
    this.timeoutMs = timeoutMs;
    this.forbiddenTokens = forbiddenTokens == null
        ? Collections.<String>emptyList()
        : Collections.unmodifiableList(forbiddenTokens);
  }

  public static ScriptExecutionOptions defaults() {
    return builder().build();
  }

  public static Builder builder() {
    return new Builder();
  }

  public long getTimeoutMs() {
    return timeoutMs;
  }

  public List<String> getForbiddenTokens() {
    return forbiddenTokens;
  }

  public static class Builder {
    private long timeoutMs = DEFAULT_TIMEOUT_MS;
    private List<String> forbiddenTokens = Arrays.asList(
        "import ",
        "System.",
        "Runtime.",
        "ProcessBuilder",
        "java.io",
        "java.net",
        "Class.forName",
        "getClass"
    );

    public Builder timeoutMs(long timeoutMs) {
      this.timeoutMs = timeoutMs;
      return this;
    }

    public Builder forbiddenTokens(List<String> forbiddenTokens) {
      this.forbiddenTokens = forbiddenTokens;
      return this;
    }

    public ScriptExecutionOptions build() {
      return new ScriptExecutionOptions(timeoutMs, forbiddenTokens);
    }
  }
}
