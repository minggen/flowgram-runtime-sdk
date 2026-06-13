package wang.minggen.flowgram.runtime.core;

/**
 * 运行时常量和字段定义对外序列化字段名集合。
 */
public final class ReportFields {
  public static final String ID = "id";
  public static final String TASK_ID = "taskID";
  public static final String INPUTS = "inputs";
  public static final String OUTPUTS = "outputs";
  public static final String WORKFLOW_STATUS = "workflowStatus";
  public static final String REPORTS = "reports";
  public static final String MESSAGES = "messages";
  public static final String STATUS = "status";
  public static final String TERMINATED = "terminated";
  public static final String START_TIME = "startTime";
  public static final String END_TIME = "endTime";
  public static final String TIME_COST = "timeCost";
  public static final String ERROR = "error";
  public static final String MESSAGE = "message";
  public static final String TIMESTAMP = "timestamp";
  public static final String STACK_TRACE = "stackTrace";
  public static final String LOG = "log";
  public static final String INFO = "info";
  public static final String DEBUG = "debug";
  public static final String WARNING = "warning";

  private ReportFields() {
  }
}
