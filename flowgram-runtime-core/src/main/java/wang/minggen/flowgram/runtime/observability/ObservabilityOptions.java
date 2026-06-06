package wang.minggen.flowgram.runtime.observability;

public class ObservabilityOptions {
  private final int maxLogsPerTask;
  private final int maxEventsPerTask;
  private final int maxSnapshotsPerNode;
  private final int maxPayloadBytes;

  private ObservabilityOptions(int maxLogsPerTask, int maxEventsPerTask, int maxSnapshotsPerNode,
                               int maxPayloadBytes) {
    this.maxLogsPerTask = maxLogsPerTask;
    this.maxEventsPerTask = maxEventsPerTask;
    this.maxSnapshotsPerNode = maxSnapshotsPerNode;
    this.maxPayloadBytes = maxPayloadBytes;
  }

  public static Builder builder() {
    return new Builder();
  }

  public static ObservabilityOptions defaults() {
    return builder().build();
  }

  public int getMaxLogsPerTask() {
    return maxLogsPerTask;
  }

  public int getMaxEventsPerTask() {
    return maxEventsPerTask;
  }

  public int getMaxSnapshotsPerNode() {
    return maxSnapshotsPerNode;
  }

  public int getMaxPayloadBytes() {
    return maxPayloadBytes;
  }

  public static class Builder {
    private int maxLogsPerTask = 1000;
    private int maxEventsPerTask = 1000;
    private int maxSnapshotsPerNode = 20;
    private int maxPayloadBytes = 64 * 1024;

    public Builder maxLogsPerTask(int maxLogsPerTask) {
      this.maxLogsPerTask = maxLogsPerTask;
      return this;
    }

    public Builder maxEventsPerTask(int maxEventsPerTask) {
      this.maxEventsPerTask = maxEventsPerTask;
      return this;
    }

    public Builder maxSnapshotsPerNode(int maxSnapshotsPerNode) {
      this.maxSnapshotsPerNode = maxSnapshotsPerNode;
      return this;
    }

    public Builder maxPayloadBytes(int maxPayloadBytes) {
      this.maxPayloadBytes = maxPayloadBytes;
      return this;
    }

    public ObservabilityOptions build() {
      return new ObservabilityOptions(
          Math.max(1, maxLogsPerTask),
          Math.max(1, maxEventsPerTask),
          Math.max(1, maxSnapshotsPerNode),
          Math.max(0, maxPayloadBytes));
    }
  }
}
