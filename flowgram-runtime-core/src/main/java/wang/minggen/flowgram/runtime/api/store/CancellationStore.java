package wang.minggen.flowgram.runtime.api.store;

public interface CancellationStore {
  void requestCancellation(String taskID);

  boolean cancellationRequested(String taskID);
}
