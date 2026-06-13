package wang.minggen.flowgram.runtime.core;

/**
 * 运行时常量和字段定义使用的常量集合。
 */
public final class RuntimeConstants {
  public static final String LOCALHOST = "127.0.0.1";
  public static final int DEFAULT_DEBUG_SERVER_PORT = 0;
  public static final String NODE_START = "start";
  public static final String NODE_END = "end";
  public static final String NODE_ASSIGN = "assign";
  public static final String NODE_CODE = "code";
  public static final String NODE_CONDITION = "condition";
  public static final String NODE_HTTP = "http";
  public static final String NODE_LLM = "llm";
  public static final String NODE_LOOP = "loop";
  public static final String NODE_BLOCK_START = "block-start";
  public static final String NODE_BLOCK_END = "block-end";
  public static final String NODE_GLOBAL = "global";
  public static final String NODE_LOOP_CONTEXT = "loop";
  public static final String LOOP_ITEM = "item";
  public static final String LOOP_INDEX = "index";
  public static final String DATA_LOOP_FOR = "loopFor";
  public static final String DATA_LOOP_OUTPUTS = "loopOutputs";
  public static final String NEXT_PORT_ID = "__flow_next_port";
  public static final String PORT_TRUE = "true";
  public static final String PORT_FALSE = "false";
  public static final String DATA_ASSIGNMENTS = "assignments";
  public static final String DATA_BODY = "body";
  public static final String DATA_HEADERS = "headers";
  public static final String DATA_EXPRESSION = "expression";
  public static final String DATA_METHOD = "method";
  public static final String DATA_OUTPUT_KEY = "outputKey";
  public static final String DATA_SCRIPT = "script";
  public static final String DATA_URL = "url";
  public static final String DEFAULT_CHARSET = "UTF-8";
  public static final String DEFAULT_HTTP_METHOD = "GET";
  public static final String DEFAULT_LLM_OUTPUT_KEY = "text";
  public static final String DEFAULT_LLM_RESPONSE = "mock-llm-response";
  public static final String DEFAULT_CODE_OUTPUT_KEY = "result";
  public static final long DEFAULT_AWAIT_TIMEOUT_MS = 5000L;
  public static final int DEFAULT_MAX_EXECUTION_STEPS = 1000;
  public static final int DEFAULT_SCRIPT_CACHE_SIZE = 256;
  public static final String HTTP_CONTENT_TYPE = "Content-Type";
  public static final String JSON_CONTENT_TYPE = "application/json; charset=utf-8";
  public static final String HTTP_GET = "GET";
  public static final String HTTP_POST = "POST";
  public static final String HTTP_PUT = "PUT";
  public static final String HTTP_DELETE = "DELETE";
  public static final String HTTP_PATCH = "PATCH";
  public static final String HTTP_HEAD = "HEAD";
  public static final String HTTP_OPTIONS = "OPTIONS";
  public static final int HTTP_OK = 200;
  public static final int HTTP_NO_CONTENT = 204;
  public static final int HTTP_NOT_FOUND = 404;
  public static final int HTTP_METHOD_NOT_ALLOWED = 405;
  public static final int HTTP_INTERNAL_ERROR = 500;
  public static final String API_RUNTIME_RUN = "/api/runtime/run";
  public static final String API_RUNTIME_CONTEXT = "/api/runtime";
  public static final String API_ENDPOINT_RUN = "/run";
  public static final String API_ENDPOINT_NODE_RUN = "/node/run";
  public static final String API_ENDPOINT_RESULT = "/result";
  public static final String API_ENDPOINT_CANVAS_STATE = "/canvas-state";
  public static final String API_ENDPOINT_LOGS = "/logs";
  public static final String API_ENDPOINT_EVENTS = "/events";
  public static final String API_ENDPOINT_VALIDATE = "/validate";
  public static final String API_ENDPOINT_REPORT = "/report";
  public static final String API_ENDPOINT_CANCEL = "/cancel";
  public static final String API_ENDPOINT_COMPONENTS = "/components";
  public static final String API_RUNTIME_RESULT = "/api/runtime/result";
  public static final String API_RUNTIME_CANVAS_STATE = "/api/runtime/canvas-state";
  public static final String API_RUNTIME_LOGS = "/api/runtime/logs";
  public static final String API_RUNTIME_EVENTS = "/api/runtime/events";
  public static final String API_RUNTIME_VALIDATE = "/api/runtime/validate";
  public static final String API_RUNTIME_REPORT = "/api/runtime/report";
  public static final String API_RUNTIME_CANCEL = "/api/runtime/cancel";
  public static final String FLOW_EDITOR_PATH = "/flow";
  public static final String FLOW_EDITOR_RESOURCE_ROOT = "META-INF/resources/flow";
  public static final String FLOW_EDITOR_INDEX = "index.html";
  public static final String INPUT_PREFIX = "input.";

  private RuntimeConstants() {
  }
}
