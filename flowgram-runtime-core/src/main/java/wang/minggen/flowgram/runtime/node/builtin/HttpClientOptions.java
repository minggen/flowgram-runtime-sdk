package wang.minggen.flowgram.runtime.node.builtin;

public class HttpClientOptions {
  private static final int DEFAULT_MAX_TOTAL_CONNECTIONS = 100;
  private static final int DEFAULT_MAX_CONNECTIONS_PER_ROUTE = 20;

  private final int maxTotal;
  private final int maxPerRoute;
  private final boolean allowPrivateNetwork;

  private HttpClientOptions(int maxTotal, int maxPerRoute, boolean allowPrivateNetwork) {
    this.maxTotal = maxTotal;
    this.maxPerRoute = maxPerRoute;
    this.allowPrivateNetwork = allowPrivateNetwork;
  }

  public static HttpClientOptions defaults() {
    return builder().build();
  }

  public static Builder builder() {
    return new Builder();
  }

  public int getMaxTotal() {
    return maxTotal;
  }

  public int getMaxPerRoute() {
    return maxPerRoute;
  }

  public boolean isAllowPrivateNetwork() {
    return allowPrivateNetwork;
  }

  public static class Builder {
    private int maxTotal = DEFAULT_MAX_TOTAL_CONNECTIONS;
    private int maxPerRoute = DEFAULT_MAX_CONNECTIONS_PER_ROUTE;
    private boolean allowPrivateNetwork;

    public Builder maxTotal(int maxTotal) {
      this.maxTotal = maxTotal;
      return this;
    }

    public Builder maxPerRoute(int maxPerRoute) {
      this.maxPerRoute = maxPerRoute;
      return this;
    }

    public Builder allowPrivateNetwork(boolean allowPrivateNetwork) {
      this.allowPrivateNetwork = allowPrivateNetwork;
      return this;
    }

    public HttpClientOptions build() {
      return new HttpClientOptions(maxTotal, maxPerRoute, allowPrivateNetwork);
    }
  }
}
