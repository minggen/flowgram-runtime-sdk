/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

declare module '*.svg'
declare module '*.png'
declare module '*.jpg'
declare module '*.module.less'

interface ImportMeta {
  env?: {
    PUBLIC_RUNTIME_MODE?: 'browser' | 'server';
    PUBLIC_RUNTIME_SERVER_DOMAIN?: string;
    PUBLIC_RUNTIME_SERVER_PORT?: string;
    PUBLIC_RUNTIME_SERVER_PROTOCOL?: string;
    PUBLIC_RUNTIME_API_BASE_PATH?: string;
  };
}
