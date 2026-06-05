/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { WorkflowNodeType } from './constants';

export const workflowNodeDisplayNames: Record<string, string> = {
  [WorkflowNodeType.Start]: '开始',
  [WorkflowNodeType.End]: '结束',
  [WorkflowNodeType.LLM]: '大模型',
  [WorkflowNodeType.HTTP]: 'HTTP 请求',
  [WorkflowNodeType.Code]: '代码',
  [WorkflowNodeType.Variable]: '变量',
  [WorkflowNodeType.Condition]: '条件分支',
  [WorkflowNodeType.MultiCondition]: '多条件分支',
  [WorkflowNodeType.Loop]: '循环',
  [WorkflowNodeType.BlockStart]: '块开始',
  [WorkflowNodeType.BlockEnd]: '块结束',
  [WorkflowNodeType.Comment]: '注释',
  [WorkflowNodeType.Continue]: '继续',
  [WorkflowNodeType.Break]: '中断',
  group: '分组',
};

export function getWorkflowNodeDisplayName(type: string): string {
  return workflowNodeDisplayNames[type] || type;
}
