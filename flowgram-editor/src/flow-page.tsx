/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { useEffect, useMemo, useState } from 'react';

import { Spin } from '@douyinfe/semi-ui';

import { FlowDocumentJSON } from './typings';
import { initialData } from './initial-data';
import {
  getFlowRuntimeRegistration,
  readFlowPageParams,
  type FlowPageParams,
} from './flow-runtime';
import { Editor } from './editor';

export function FlowPage() {
  const params = useMemo<FlowPageParams>(() => readFlowPageParams(), []);
  const runtime = getFlowRuntimeRegistration();
  const [data, setData] = useState<FlowDocumentJSON>();

  useEffect(() => {
    let disposed = false;
    Promise.resolve(runtime.storage.load?.(params))
      .then((loaded) => {
        if (!disposed) {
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
