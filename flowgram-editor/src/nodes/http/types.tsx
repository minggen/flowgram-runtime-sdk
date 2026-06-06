/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { FlowNodeJSON } from '@flowgram.ai/free-layout-editor';
import { IFlowTemplateValue, IJsonSchema } from '@flowgram.ai/form-materials';

export interface HTTPNodeJSON extends FlowNodeJSON {
  data: {
    title: string;
    outputs: IJsonSchema<'object'>;
    api: {
      method: 'GET' | 'POST' | 'PUT' | 'DELETE' | 'PATCH' | 'HEAD';
      url: IFlowTemplateValue;
    };
    headersText: IFlowTemplateValue;
    paramsText: IFlowTemplateValue;
    body: {
      bodyType: 'none' | 'form-data' | 'x-www-form-urlencoded' | 'raw-text' | 'JSON';
      content?: IFlowTemplateValue;
    };
    advanced?: {
      preProcessScript?: {
        language: 'magic-script';
        content: string;
      };
      postProcessScript?: {
        language: 'magic-script';
        content: string;
      };
    };
    timeout: {
      retryTimes: number;
      timeout: number;
    };
  };
}
