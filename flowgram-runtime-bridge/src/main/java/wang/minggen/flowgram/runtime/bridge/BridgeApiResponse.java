package wang.minggen.flowgram.runtime.bridge;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 前后端桥接层的响应结果对象。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BridgeApiResponse<T> {
  private boolean success;
  private String code;
  private String message;
  private T data;

  public static <T> BridgeApiResponse<T> success(T data) {
    return new BridgeApiResponse<T>(true, null, null, data);
  }

  public static <T> BridgeApiResponse<T> failure(String code, String message) {
    return new BridgeApiResponse<T>(false, code, message, null);
  }
}
