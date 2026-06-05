package wang.minggen.flowgram.runtime.exception;

public class FlowRuntimeException extends RuntimeException {
  private final RuntimeErrorCode errorCode;

  public FlowRuntimeException(RuntimeErrorCode errorCode, String message) {
    super(errorCode.name() + ": " + message);
    this.errorCode = errorCode;
  }

  public FlowRuntimeException(RuntimeErrorCode errorCode, String message, Throwable cause) {
    super(errorCode.name() + ": " + message, cause);
    this.errorCode = errorCode;
  }

  public RuntimeErrorCode getErrorCode() {
    return errorCode;
  }
}
