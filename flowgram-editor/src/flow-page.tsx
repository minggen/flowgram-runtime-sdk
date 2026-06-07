/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { useEffect, useMemo, useState } from 'react';

import { Spin } from '@douyinfe/semi-ui';

import { FlowDocumentJSON } from './typings';
import {
  readRuntimeMode,
  readRuntimeServerConfig,
} from './plugins/runtime-plugin/runtime-server-config';
import { WorkflowRuntimeServerClient } from './plugins/runtime-plugin/client';
import { initialData } from './initial-data';
import {
  getFlowRuntimeRegistration,
  readFlowPageParams,
  registerFlowRuntime,
  type FlowPageParams,
} from './flow-runtime';
import { Editor } from './editor';

export function FlowPage() {
  const params = useMemo<FlowPageParams>(() => readFlowPageParams(), []);
  const runtime = getFlowRuntimeRegistration();
  const [data, setData] = useState<FlowDocumentJSON>();

  useEffect(() => {
    let disposed = false;
    Promise.all([loadFlowData(runtime, params), loadServerComponents(params)])
      .then(([loaded, components]) => {
        if (!disposed) {
          if (components) {
            registerFlowRuntime({ components });
          }
          setData(loaded || initialData);
        }
      })
      .catch((error) => {
        console.error('Load flow failed', error);
        if (!disposed) {
          setData(initialData);
        }
      });
    return () => {
      disposed = true;
    };
  }, [params, runtime.storage]);

  const handleSave = (nextData: FlowDocumentJSON) => {
    if (params.type !== 'edit') {
      return;
    }
    runtime.storage.save?.(params, nextData);
  };

  if (!data) {
    return (
      <div
        style={{ height: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center' }}
      >
        <Spin size="large" />
      </div>
    );
  }

  return (
    <Editor
      data={data}
      registries={runtime.nodeRegistries}
      readonly={params.type === 'view' || params.type === 'log'}
      onSave={handleSave}
    />
  );
}

async function loadFlowData(
  runtime: ReturnType<typeof getFlowRuntimeRegistration>,
  params: FlowPageParams
): Promise<FlowDocumentJSON | undefined> {
  return Promise.resolve(runtime.storage.load?.(params));
}

async function loadServerComponents(params: FlowPageParams) {
  if (readRuntimeMode() !== 'server') {
    return undefined;
  }
  const client = new WorkflowRuntimeServerClient();
  client.init(readRuntimeServerConfig());
  try {
    return await client.ListComponents({ bizType: params.bizType });
  } catch (error) {
    console.error('Load server components failed', error);
    return undefined;
  }
}
