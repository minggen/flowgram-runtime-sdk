package wang.minggen.flowgram.runtime.node.builtin;

import wang.minggen.flowgram.runtime.core.RuntimeConstants;
import wang.minggen.flowgram.runtime.expression.ExpressionService;
import wang.minggen.flowgram.runtime.node.ExecutionContext;
import wang.minggen.flowgram.runtime.node.ExecutionResult;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.util.Maps;

import java.util.Map;

/**
 * 内置节点执行器的节点执行实现。
 */
public class HttpNodeExecutor implements NodeExecutor, java.io.Closeable {
  private final HttpNodeConfigParser configParser = new HttpNodeConfigParser();
  private final HttpRequestFactory requestFactory = new HttpRequestFactory();
  private final RuntimeHttpClient httpClient;
  private final HttpScriptProcessor scriptProcessor = new HttpScriptProcessor();
  private final HttpNodeOutputMapper outputMapper = new HttpNodeOutputMapper();

  public HttpNodeExecutor() {
    this(new ApacheRuntimeHttpClient());
  }

  public HttpNodeExecutor(RuntimeHttpClient httpClient) {
    this.httpClient = httpClient == null ? new ApacheRuntimeHttpClient() : httpClient;
  }

  @Override
  public String type() {
    return RuntimeConstants.NODE_HTTP;
  }

  @Override
  public ExecutionResult execute(ExecutionContext context) throws Exception {
    ExpressionService expressionService = context.getExpressionService() == null
        ? new ExpressionService(RuntimeConstants.DEFAULT_SCRIPT_CACHE_SIZE)
        : context.getExpressionService();
    HttpNodeConfig config = configParser.parse(context, expressionService);
    Map<String, Object> originalRequest = requestFactory.detail(config);
    Object preProcessResult = scriptProcessor.preProcess(config, context, expressionService, originalRequest);
    Map<String, Object> preProcessOverrides = preProcessResult instanceof Map
        ? Maps.cast(preProcessResult)
        : null;
    HttpRequestData requestData = requestFactory.create(config, preProcessOverrides);
    Map<String, Object> request = requestFactory.detail(requestData);
    Map<String, Object> response = httpClient.execute(requestData);
    Object postProcessResult = scriptProcessor.postProcess(config, context, expressionService, request, response);
    return new ExecutionResult(outputMapper.outputs(context, request, response, preProcessResult, postProcessResult));
  }

  public void close() throws java.io.IOException {
    httpClient.close();
  }
}
