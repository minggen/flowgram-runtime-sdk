package wang.minggen.flowgram.runtime.node;

public interface NodeExecutor {

  String type();

  ExecutionResult execute(ExecutionContext context) throws Exception;
}
