/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { IFlowTemplateValue } from '@flowgram.ai/form-materials';

export const EMPTY_TEMPLATE: IFlowTemplateValue = {
  type: 'template',
  content: '',
};

export const EMPTY_JSON_TEMPLATE: IFlowTemplateValue = {
  type: 'template',
  content: '{}',
};

export const MULTILINE_EDITOR_OPTIONS = {
  minHeight: 120,
};

export const contentTypeByBodyType = (bodyType: string): string | undefined => {
  switch (bodyType) {
    case 'JSON':
      return 'application/json';
    case 'raw-text':
      return 'text/plain';
    case 'form-data':
      return 'multipart/form-data';
    case 'x-www-form-urlencoded':
      return 'application/x-www-form-urlencoded';
    default:
      return undefined;
  }
};

export const applyContentTypeHeader = (
  headers: IFlowTemplateValue | undefined,
  bodyType: string
): IFlowTemplateValue => {
  const contentType = contentTypeByBodyType(bodyType);
  const current = headers?.content?.trim();
  if (!current) {
    return {
      type: 'template',
      content: contentType
        ? JSON.stringify({ 'Content-Type': contentType }, null, 2)
        : JSON.stringify({}, null, 2),
    };
  }

  try {
    const parsed = JSON.parse(current);
    if (!parsed || Array.isArray(parsed) || typeof parsed !== 'object') {
      return headers || EMPTY_JSON_TEMPLATE;
    }
    if (contentType) {
      parsed['Content-Type'] = contentType;
    } else {
      delete parsed['Content-Type'];
    }
    return {
      type: 'template',
      content: JSON.stringify(parsed, null, 2),
    };
  } catch {
    return headers || EMPTY_JSON_TEMPLATE;
  }
};
