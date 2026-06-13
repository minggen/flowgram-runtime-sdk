package wang.minggen.flowgram.runtime.bridge;

import wang.minggen.flowgram.runtime.node.NodeExecutor;

/**
 * 组件组合扩展点：同时描述编辑器侧组件定义和运行时执行器。
 *
 * <p>底层仍然保留 ComponentDefinition 与 NodeExecutor 两个独立 SPI，方便只扩展展示或只替换执行逻辑；
 * 业务方如果一个节点的“定义”和“执行”天然成对，则实现这个接口即可一次注册。</p>
 */
public interface ComponentExtension {
  ComponentDefinition definition();

  NodeExecutor executor();
}
