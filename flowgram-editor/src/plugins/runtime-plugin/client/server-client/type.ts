/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

export interface ServerError {
  code: string | number;
  message: string;
}

export interface NodeRunInput {
  schema: string;
  nodeID: string;
  inputs: Record<string, unknown>;
}

export interface NodeRunOutput {
  taskID: string;
}

export interface ComponentDefinition {
  type: string;
  title?: string;
  category?: string;
  description?: string;
  version?: string;
  icon?: string;
  tags?: string[];
  bizTypes?: string[];
  config?: Record<string, unknown>;
}

export interface ServerEnvelope<T> {
  success: boolean;
  data?: T;
  code?: string | number;
  message?: string;
}
