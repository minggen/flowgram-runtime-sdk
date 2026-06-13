package wang.minggen.flowgram.runtime.api;

/**
 * 工作流运行时 API使用的枚举定义。
 */
public enum ParallelMergeStrategy {
  ERROR_ON_CONFLICT,
  LAST_WINS,
  COLLECT_ALL
}
