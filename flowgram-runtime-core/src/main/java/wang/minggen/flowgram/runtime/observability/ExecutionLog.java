package wang.minggen.flowgram.runtime.observability;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 运行时可观测性模型的核心类型。
 */
@Data
@NoArgsConstructor
public class ExecutionLog {
  private long sequence;
  private long timestamp;
  private String taskID;
  private String nodeID;
  private String nodeType;
  private String eventType;
  private String message;
  private String errorMessage;
  private String traceID;
  private String spanID;
  private String level;
  private long durationMs;
  private String inputSummary;
  private String outputSummary;
  private Map<String, Object> inputDetail;
  private Map<String, Object> outputDetail;
  private Object dataDetail;
  private String stackTrace;
  private String loopID;
  private Integer loopIteration;
  private Object loopItem;

  public ExecutionLog(long sequence, long timestamp, String taskID, String nodeID, String nodeType,
                      String eventType, String message, String errorMessage) {
    this.sequence = sequence;
    this.timestamp = timestamp;
    this.taskID = taskID;
    this.nodeID = nodeID;
    this.nodeType = nodeType;
    this.eventType = eventType;
    this.message = message;
    this.errorMessage = errorMessage;
  }
}
