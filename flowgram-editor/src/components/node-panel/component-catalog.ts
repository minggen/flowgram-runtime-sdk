/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import type { FlowNodeRegistry } from '../../typings';
import { getWorkflowNodeDisplayName } from '../../nodes/display-name';

export interface ComponentDefinition {
  type: string;
  title?: string;
  category?: string;
  description?: string;
  version?: string;
  icon?: string;
  tags?: string[];
  bizTypes?: string[];
  config?: Record<string, unknown>;
}

export interface ComponentCatalogItem {
  type: string;
  title: string;
  category?: string;
  description?: string;
  version?: string;
  icon?: string;
  tags: string[];
  registry?: FlowNodeRegistry;
  component?: ComponentDefinition;
  disabled: boolean;
  disabledReason?: string;
}

export interface ComponentCatalogGroup {
  category: string;
  title: string;
  items: ComponentCatalogItem[];
}

interface MergeComponentCatalogOptions {
  registries: FlowNodeRegistry[];
  components?: ComponentDefinition[];
  bizType?: string;
  getDisplayName?: (type: string) => string;
}

export function mergeComponentCatalog(
  options: MergeComponentCatalogOptions
): ComponentCatalogItem[] {
  const displayName = options.getDisplayName || getWorkflowNodeDisplayName;
  const items = new Map<string, ComponentCatalogItem>();

  options.registries
    .filter((registry) => registry.meta.nodePanelVisible !== false)
    .forEach((registry) => {
      const type = String(registry.type);
      items.set(type, {
        type,
        title: displayName(type),
        description: registry.info?.description,
        icon: registry.info?.icon,
        tags: [],
        registry,
        disabled: false,
      });
    });

  (options.components || []).forEach((component) => {
    if (!matchesBizType(component.bizTypes, options.bizType)) {
      items.delete(component.type);
      return;
    }

    const current = items.get(component.type);
    const merged: ComponentCatalogItem = {
      type: component.type,
      title: component.title || current?.title || displayName(component.type),
      category: component.category || current?.category,
      description: component.description || current?.description,
      version: component.version || current?.version,
      icon: component.icon || current?.icon,
      tags: component.tags || current?.tags || [],
      registry: current?.registry,
      component,
      disabled: !current?.registry,
      disabledReason: current?.registry ? undefined : '组件未接入前端渲染器',
    };
    items.set(component.type, merged);
  });

  return Array.from(items.values());
}

export function filterComponentCatalog(
  items: ComponentCatalogItem[],
  keyword: string | undefined
): ComponentCatalogItem[] {
  const text = normalizeKeyword(keyword);
  if (!text) {
    return items;
  }
  return items.filter((item) =>
    [item.type, item.title, item.category, item.description, item.version, ...item.tags].some(
      (value) => normalizeKeyword(value).includes(text)
    )
  );
}

export function groupComponentCatalog(items: ComponentCatalogItem[]): ComponentCatalogGroup[] {
  const groups = new Map<string, ComponentCatalogItem[]>();
  items.forEach((item) => {
    const category = item.category || 'basic';
    const groupItems = groups.get(category) || [];
    groupItems.push(item);
    groups.set(category, groupItems);
  });

  return Array.from(groups.entries())
    .sort(([left], [right]) => categoryOrder(left) - categoryOrder(right))
    .map(([category, groupItems]) => ({
      category,
      title: getComponentCategoryLabel(category),
      items: groupItems,
    }));
}

export function getComponentCategoryLabel(category: string | undefined): string {
  if (!category) {
    return '基础组件';
  }
  return (
    {
      basic: '基础组件',
      flow: '流程组件',
      logic: '逻辑组件',
      integration: '集成组件',
      ai: 'AI 组件',
      biz: '业务组件',
    }[category] || category
  );
}

function matchesBizType(bizTypes: string[] | undefined, bizType: string | undefined): boolean {
  if (!bizTypes || bizTypes.length === 0 || !bizType) {
    return true;
  }
  return bizTypes.includes(bizType);
}

function normalizeKeyword(value: string | undefined): string {
  return (value || '').trim().toLowerCase();
}

function categoryOrder(category: string): number {
  const orders: Record<string, number> = {
    flow: 10,
    basic: 20,
    integration: 30,
    logic: 40,
    ai: 50,
    biz: 60,
  };
  return orders[category] || 1000;
}
