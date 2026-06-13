/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { nanoid } from 'nanoid';

import { WorkflowNodeType } from '../constants';
import { FlowNodeRegistry } from '../../typings';
import iconHTTP from '../../assets/icon-http.svg';
import { formMeta } from './form-meta';

let index = 0;

export const HTTPNodeRegistry: FlowNodeRegistry = {
  type: WorkflowNodeType.HTTP,
  info: {
    icon: iconHTTP,
    description: '发起 HTTP 请求，支持配置 URL、headers、params 和 body。',
  },
  meta: {
    defaultPorts: [{ type: 'input' }, { type: 'output' }],
    size: {
      width: 360,
      height: 390,
    },
  },
  onAdd() {
    return {
      id: `http_${nanoid(5)}`,
      type: 'http',
      data: {
        title: `HTTP 请求_${++index}`,
        api: {
          method: 'GET',
        },
        headersText: {
          type: 'template',
          content: '{}',
        },
        paramsText: {
          type: 'template',
          content: '{}',
        },
        body: {
          bodyType: 'none',
          content: {
            type: 'template',
            content: '',
          },
        },
        advanced: {
          preProcessScript: {
            language: 'magic-script',
            content: '',
          },
          postProcessScript: {
            language: 'magic-script',
            content: '',
          },
        },
        outputs: {
          type: 'object',
          properties: {
            body: { type: 'string' },
            headers: { type: 'object' },
            statusCode: { type: 'integer' },
            request: { type: 'object' },
            response: { type: 'object' },
            preProcessResult: { type: 'object' },
            postProcessResult: { type: 'object' },
          },
        },
      },
    };
  },
  formMeta: formMeta,
};
