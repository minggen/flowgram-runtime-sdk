package wang.minggen.flowgram.runtime.node.builtin;

public class HttpClientOptions {
  private final int maxTotal;
  private final int maxPerRoute;

  private HttpClientOptions(int maxTotal, int maxPerRoute) {
    this.maxTotal = maxTotal;
    this.maxPerRoute = maxPerRoute;
  }

  public static HttpClientOptions defaults() {
    return new HttpClientOptions(100, 20);
  }

  public int getMaxTotal() {
    return maxTotal;
  }

  public int getMaxPerRoute() {
    return maxPerRoute;
  }
}
