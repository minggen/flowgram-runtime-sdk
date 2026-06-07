/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import type { ServerConfig } from './type';

export type RuntimeMode = 'browser' | 'server';

export function readRuntimeMode(search = window.location.search): RuntimeMode {
  const params = new URLSearchParams(search);
  const mode = params.get('runtimeMode') || import.meta.env?.PUBLIC_RUNTIME_MODE || 'server';
  return mode === 'browser' ? 'browser' : 'server';
}

export function readRuntimeServerConfig(search = window.location.search): ServerConfig {
  const params = new URLSearchParams(search);
  return {
    domain:
      params.get('runtimeServerDomain') ||
      import.meta.env?.PUBLIC_RUNTIME_SERVER_DOMAIN ||
      '127.0.0.1',
    port: Number(
      params.get('runtimeServerPort') || import.meta.env?.PUBLIC_RUNTIME_SERVER_PORT || 4000
    ),
    protocol:
      params.get('runtimeServerProtocol') ||
      import.meta.env?.PUBLIC_RUNTIME_SERVER_PROTOCOL ||
      'http',
  };
}
