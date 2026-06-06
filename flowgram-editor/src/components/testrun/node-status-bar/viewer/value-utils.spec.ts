/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import assert from 'node:assert/strict';

import {
  formatCopyText,
  formatPreviewTitle,
  formatPreviewText,
  getCollectionSummary,
  isLongPrimitivePreview,
} from './value-utils';

const longText = 'a'.repeat(140);

assert.equal(formatPreviewText(longText), `${'a'.repeat(96)}...`);
assert.equal(isLongPrimitivePreview(longText), true);
assert.equal(formatCopyText({ token: 'abc', count: 2 }), '{\n  "token": "abc",\n  "count": 2\n}');
assert.equal(getCollectionSummary({ a: 1, b: 2 }), '{2 个字段}');
assert.equal(getCollectionSummary([1, 2, 3]), '[3 项]');
assert.equal(formatPreviewTitle('Outputs', 'result.items[0]'), 'Outputs / result.items[0]');
assert.equal(formatPreviewTitle('Inputs'), 'Inputs');

console.log('value-utils.spec passed');
