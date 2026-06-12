package wang.minggen.flowgram.runtime.api.store;

public interface LeaseStore {
  boolean acquireLease(String leaseKey, String owner, long ttlMs);

  boolean releaseLease(String leaseKey, String owner);
}
