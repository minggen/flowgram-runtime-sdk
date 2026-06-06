/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

const PREVIEW_TEXT_LIMIT = 96;
const JSON_INDENT_SIZE = 2;

export const formatCopyText = (value: unknown): string => {
  if (typeof value === 'string') {
    return value;
  }

  if (value === undefined) {
    return 'undefined';
  }

  try {
    return JSON.stringify(value, null, JSON_INDENT_SIZE);
  } catch {
    return String(value);
  }
};

export const isLongPrimitivePreview = (value: unknown): boolean =>
  typeof value === 'string' && value.length > PREVIEW_TEXT_LIMIT;

export const formatPreviewText = (value: unknown): string => {
  const text = String(value);

  if (text.length <= PREVIEW_TEXT_LIMIT) {
    return text;
  }

  return `${text.slice(0, PREVIEW_TEXT_LIMIT)}...`;
};

export const getCollectionSummary = (value: unknown): string => {
  if (Array.isArray(value)) {
    return `[${value.length} 项]`;
  }

  if (value && typeof value === 'object') {
    return `{${Object.keys(value).length} 个字段}`;
  }

  return '';
};

export const formatPreviewTitle = (rootTitle: string, fieldPath?: string): string => {
  if (!fieldPath) {
    return rootTitle;
  }

  return `${rootTitle} / ${fieldPath}`;
};
