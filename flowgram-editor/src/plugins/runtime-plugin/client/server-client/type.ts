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

export interface ServerEnvelope<T> {
  success: boolean;
  data?: T;
  code?: string | number;
  message?: string;
}
