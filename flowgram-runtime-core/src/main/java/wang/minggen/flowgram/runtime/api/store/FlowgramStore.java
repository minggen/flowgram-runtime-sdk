package wang.minggen.flowgram.runtime.api.store;

public interface FlowgramStore extends TaskStore, TraceStore, CancellationStore, LeaseStore {
  void clear();
}
