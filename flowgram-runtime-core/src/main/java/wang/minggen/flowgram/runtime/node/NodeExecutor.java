package wang.minggen.flowgram.runtime.node;

/**
 * 节点执行契约的扩展契约。
 */
public interface NodeExecutor {

  String type();

  ExecutionResult execute(ExecutionContext context) throws Exception;
}
