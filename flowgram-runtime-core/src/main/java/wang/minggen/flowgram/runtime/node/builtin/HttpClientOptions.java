package wang.minggen.flowgram.runtime.node.builtin;

public class HttpClientOptions {
  private static final int DEFAULT_MAX_TOTAL_CONNECTIONS = 100;
  private static final int DEFAULT_MAX_CONNECTIONS_PER_ROUTE = 20;

  private final int maxTotal;
  private final int maxPerRoute;

  private HttpClientOptions(int maxTotal, int maxPerRoute) {
    this.maxTotal = maxTotal;
    this.maxPerRoute = maxPerRoute;
  }

  public static HttpClientOptions defaults() {
    return new HttpClientOptions(DEFAULT_MAX_TOTAL_CONNECTIONS, DEFAULT_MAX_CONNECTIONS_PER_ROUTE);
  }

  public int getMaxTotal() {
    return maxTotal;
  }

  public int getMaxPerRoute() {
    return maxPerRoute;
  }
}
