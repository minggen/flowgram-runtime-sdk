package wang.minggen.flowgram.runtime.node.builtin;

/**
 * 内置节点执行器的核心类型。
 */
final class HttpNodeConstants {
  static final String BODY_TYPE_NONE = "none";
  static final String BODY_TYPE_JSON = "JSON";
  static final String BODY_TYPE_RAW_TEXT = "raw-text";
  static final String BODY_TYPE_FORM_DATA = "form-data";
  static final String BODY_TYPE_FORM_URLENCODED = "x-www-form-urlencoded";

  static final String HEADER_ACCEPT = "Accept";
  static final String HEADER_CONTENT_TYPE = "Content-Type";
  static final String HEADER_USER_AGENT = "User-Agent";

  static final String CONTENT_TYPE_JSON = "application/json";
  static final String CONTENT_TYPE_TEXT = "text/plain";
  static final String CONTENT_TYPE_FORM_URLENCODED = "application/x-www-form-urlencoded";
  static final String CONTENT_TYPE_MULTIPART_PREFIX = "multipart/form-data; boundary=";

  static final String FIELD_API_METHOD = "api.method";
  static final String FIELD_API_URL = "api.url";
  static final String FIELD_HEADERS_TEXT = "headersText";
  static final String FIELD_PARAMS_TEXT = "paramsText";
  static final String FIELD_BODY_TYPE = "bodyType";
  static final String FIELD_BODY_CONTENT = "content";
  static final String FIELD_TIMEOUT = "timeout.timeout";
  static final String FIELD_RETRY_TIMES = "timeout.retryTimes";
  static final String FIELD_PRE_PROCESS_SCRIPT = "advanced.preProcessScript";
  static final String FIELD_POST_PROCESS_SCRIPT = "advanced.postProcessScript";

  static final String OUTPUT_STATUS = "status";
  static final String OUTPUT_STATUS_CODE = "statusCode";
  static final String OUTPUT_REQUEST = "request";
  static final String OUTPUT_RESPONSE = "response";
  static final String OUTPUT_PRE_PROCESS_RESULT = "preProcessResult";
  static final String OUTPUT_POST_PROCESS_RESULT = "postProcessResult";
  static final String OUTPUTS = "outputs";

  private HttpNodeConstants() {
  }
}
