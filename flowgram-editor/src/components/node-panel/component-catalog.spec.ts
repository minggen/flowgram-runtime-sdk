/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import assert from 'node:assert/strict';

import type { FlowNodeRegistry } from '../../typings';
import {
  filterComponentCatalog,
  getComponentCategoryLabel,
  groupComponentCatalog,
  mergeComponentCatalog,
} from './component-catalog';

function registry(type: string, title?: string): FlowNodeRegistry {
  return {
    type,
    meta: {},
    info: {
      icon: `${type}.svg`,
      description: title || type,
    },
  } as FlowNodeRegistry;
}

(() => {
  const items = mergeComponentCatalog({
    registries: [registry('http', 'HTTP')],
    components: [
      {
        type: 'http',
        title: 'HTTP 请求',
        category: 'integration',
        description: '调用 HTTP 服务',
        version: '1.0.0',
        bizTypes: ['crm'],
      },
    ],
    bizType: 'crm',
    getDisplayName: (type) => type,
  });

  assert.equal(items.length, 1);
  assert.equal(items[0].type, 'http');
  assert.equal(items[0].title, 'HTTP 请求');
  assert.equal(items[0].category, 'integration');
  assert.equal(items[0].description, '调用 HTTP 服务');
  assert.equal(items[0].version, '1.0.0');
  assert.equal(items[0].registry?.type, 'http');
  assert.equal(items[0].disabled, false);
})();

(() => {
  const items = mergeComponentCatalog({
    registries: [registry('http'), registry('code'), registry('llm')],
    components: [
      {
        type: 'http',
        title: 'HTTP 请求',
        category: 'integration',
        tags: ['接口'],
        description: '调用外部服务',
      },
      {
        type: 'code',
        title: '代码',
        category: 'logic',
        tags: ['magic-script'],
        description: '执行脚本',
      },
    ],
  });

  assert.deepEqual(
    filterComponentCatalog(items, 'magic').map((item) => item.type),
    ['code']
  );
  assert.deepEqual(
    filterComponentCatalog(items, '外部').map((item) => item.type),
    ['http']
  );
})();

(() => {
  const groups = groupComponentCatalog([
    { type: 'llm', title: '大模型', category: 'ai', tags: [], disabled: false },
    { type: 'http', title: 'HTTP 请求', category: 'integration', tags: [], disabled: false },
    { type: 'code', title: '代码', category: 'logic', tags: [], disabled: false },
    { type: 'custom', title: '自定义', tags: [], disabled: true },
  ]);

  assert.deepEqual(
    groups.map((group) => ({
      category: group.category,
      title: group.title,
      types: group.items.map((item) => item.type),
    })),
    [
      { category: 'basic', title: '基础组件', types: ['custom'] },
      { category: 'integration', title: '集成组件', types: ['http'] },
      { category: 'logic', title: '逻辑组件', types: ['code'] },
      { category: 'ai', title: 'AI 组件', types: ['llm'] },
    ]
  );
  assert.equal(getComponentCategoryLabel('biz'), '业务组件');
  assert.equal(getComponentCategoryLabel('unknown'), 'unknown');
})();

(() => {
  const items = mergeComponentCatalog({
    registries: [registry('code'), registry('llm')],
    components: [
      { type: 'code', title: '代码', bizTypes: ['erp'] },
      { type: 'remote-only', title: '远端组件', bizTypes: [] },
    ],
    bizType: 'crm',
    getDisplayName: (type) => `本地 ${type}`,
  });

  assert.deepEqual(
    items.map((item) => ({ type: item.type, title: item.title, disabled: item.disabled })),
    [
      { type: 'llm', title: '本地 llm', disabled: false },
      { type: 'remote-only', title: '远端组件', disabled: true },
    ]
  );
})();
