package wang.minggen.flowgram.runtime.util;

import java.io.PrintWriter;
import java.io.StringWriter;

public final class Exceptions {

  private Exceptions() {
  }

  public static Throwable rootCause(Throwable throwable) {
    if (throwable == null) {
      return null;
    }
    Throwable current = throwable;
    while (current.getCause() != null) {
      current = current.getCause();
    }
    return current;
  }

  public static String stackTrace(Throwable throwable) {
    if (throwable == null) {
      return null;
    }
    StringWriter writer = new StringWriter();
    throwable.printStackTrace(new PrintWriter(writer));
    return writer.toString();
  }
}
