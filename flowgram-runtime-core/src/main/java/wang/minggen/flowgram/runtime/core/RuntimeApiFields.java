package wang.minggen.flowgram.runtime.core;

/**
 * 运行时常量和字段定义对外序列化字段名集合。
 */
public final class RuntimeApiFields {
  public static final String TASK_ID = "taskID";
  public static final String NODE_ID = "nodeID";
  public static final String SCHEMA = "schema";
  public static final String INPUTS = "inputs";
  public static final String OUTPUTS = "outputs";
  public static final String CANCELLED = "cancelled";
  public static final String SINCE_VERSION = "sinceVersion";
  public static final String SINCE_SEQUENCE = "sinceSequence";
  public static final String CATEGORY = "category";
  public static final String BIZ_TYPE = "bizType";

  private RuntimeApiFields() {
  }
}
