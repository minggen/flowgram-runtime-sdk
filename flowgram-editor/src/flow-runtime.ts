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

const runtimeRegistration: FlowRuntimeRegistration = {
  nodeRegistries: defaultNodeRegistries,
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
