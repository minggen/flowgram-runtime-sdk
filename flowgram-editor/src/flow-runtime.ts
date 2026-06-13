/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { FlowDocumentJSON, FlowNodeRegistry } from './typings';
import { nodeRegistries as defaultNodeRegistries } from './nodes';
import type { ComponentDefinition } from './components/node-panel/component-catalog';

export interface FlowPageParams {
  type: 'log' | 'view' | 'edit';
  bizType?: string;
  bizId?: string;
  runId?: string;
}

export interface FlowRuntimeStorage {
  load?: (
    params: FlowPageParams
  ) => Promise<FlowDocumentJSON | undefined> | FlowDocumentJSON | undefined;
  save?: (params: FlowPageParams, data: FlowDocumentJSON) => Promise<void> | void;
}

export interface FlowRuntimeRegistration {
  storage?: FlowRuntimeStorage;
  nodeRegistries?: FlowNodeRegistry[];
  components?: ComponentDefinition[];
}

interface BridgeApiResponse<T> {
  success: boolean;
  code?: string | null;
  message?: string | null;
  data?: T | null;
}

interface BridgeCanvas {
  bizType: string;
  bizId: string;
  name?: string;
  schema?: FlowDocumentJSON;
}

const DEFAULT_API_BASE_PATH = '/flowgram/api';

const runtimeRegistration: FlowRuntimeRegistration = {
  nodeRegistries: defaultNodeRegistries,
  storage: createSpringBootCanvasStorage(),
};
const emptyStorage: FlowRuntimeStorage = {};

export function registerFlowRuntime(registration: FlowRuntimeRegistration) {
  if (registration.storage) {
    runtimeRegistration.storage = registration.storage;
  }
  if (registration.nodeRegistries) {
    runtimeRegistration.nodeRegistries = registration.nodeRegistries;
  }
  if (registration.components) {
    runtimeRegistration.components = registration.components;
  }
}

export function getFlowRuntimeRegistration(): Required<FlowRuntimeRegistration> {
  return {
    storage: runtimeRegistration.storage || emptyStorage,
    nodeRegistries: runtimeRegistration.nodeRegistries || defaultNodeRegistries,
    components: runtimeRegistration.components || [],
  };
}

export function readFlowPageParams(search = window.location.search): FlowPageParams {
  const params = new URLSearchParams(search);
  const type = params.get('type');
  return {
    type: type === 'log' || type === 'view' || type === 'edit' ? type : 'edit',
    bizType: params.get('bizType') || undefined,
    bizId: params.get('bizId') || undefined,
    runId: params.get('runId') || undefined,
  };
}

export function isFlowPagePath(pathname = window.location.pathname): boolean {
  const normalized = pathname.replace(/\/+$/, '');
  return normalized.endsWith('/flow') || normalized.endsWith('/flow/index.html');
}

export function createSpringBootCanvasStorage(apiBasePath = DEFAULT_API_BASE_PATH): FlowRuntimeStorage {
  return {
    async load(params) {
      const normalized = normalizeCanvasParams(params);
      if (!normalized) {
        return undefined;
      }
      const response = await requestBridge<BridgeCanvas>(
        `${apiBasePath}/canvas?bizType=${encodeURIComponent(normalized.bizType)}&bizId=${encodeURIComponent(
          normalized.bizId
        )}`
      );
      return response?.schema;
    },
    async save(params, data) {
      const normalized = normalizeCanvasParams(params);
      if (!normalized) {
        return;
      }
      await requestBridge<void>(`${apiBasePath}/canvas`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          bizType: normalized.bizType,
          bizId: normalized.bizId,
          name: `${normalized.bizType}/${normalized.bizId}`,
          schema: data,
        }),
      });
    },
  };
}

function normalizeCanvasParams(
  params: FlowPageParams
): Required<Pick<FlowPageParams, 'bizType' | 'bizId'>> | undefined {
  if (!params.bizType || !params.bizId) {
    return undefined;
  }
  return {
    bizType: params.bizType,
    bizId: params.bizId,
  };
}

async function requestBridge<T>(url: string, init?: RequestInit): Promise<T | undefined> {
  const response = await fetch(url, init);
  if (!response.ok) {
    throw new Error(`FlowGram canvas request failed: ${response.status} ${response.statusText}`);
  }
  const payload = (await response.json()) as BridgeApiResponse<T>;
  if (!payload.success) {
    throw new Error(payload.message || payload.code || 'FlowGram canvas request failed.');
  }
  return payload.data || undefined;
}
