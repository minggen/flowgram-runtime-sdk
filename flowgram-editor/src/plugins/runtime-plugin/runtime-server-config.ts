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
  const port =
    params.get('runtimeServerPort') ||
    import.meta.env?.PUBLIC_RUNTIME_SERVER_PORT ||
    window.location.port;
  const apiBasePath =
    params.get('runtimeApiBasePath') ||
    import.meta.env?.PUBLIC_RUNTIME_API_BASE_PATH ||
    '/flowgram/api';
  return {
    domain:
      params.get('runtimeServerDomain') ||
      import.meta.env?.PUBLIC_RUNTIME_SERVER_DOMAIN ||
      window.location.hostname ||
      '127.0.0.1',
    port: port ? Number(port) : undefined,
    protocol:
      params.get('runtimeServerProtocol') ||
      import.meta.env?.PUBLIC_RUNTIME_SERVER_PROTOCOL ||
      window.location.protocol.replace(':', '') ||
      'http',
    apiBasePath,
  };
}
