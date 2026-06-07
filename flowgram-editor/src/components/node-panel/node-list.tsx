/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import React, { FC, useMemo, useState } from 'react';

import styled from 'styled-components';
import { NodePanelRenderProps } from '@flowgram.ai/free-node-panel-plugin';
import {
  useClientContext,
  WorkflowNodeEntity,
  WorkflowPortEntity,
} from '@flowgram.ai/free-layout-editor';
import { Input, Tooltip } from '@douyinfe/semi-ui';
import { IconSearch } from '@douyinfe/semi-icons';

import { canContainNode } from '../../utils';
import { FlowNodeRegistry } from '../../typings';
import { getFlowRuntimeRegistration, readFlowPageParams } from '../../flow-runtime';
import {
  ComponentCatalogItem,
  filterComponentCatalog,
  groupComponentCatalog,
  mergeComponentCatalog,
} from './component-catalog';

const NodeWrap = styled.div`
  width: 100%;
  min-height: 44px;
  border-radius: 6px;
  display: flex;
  align-items: flex-start;
  cursor: pointer;
  padding: 8px 10px;
  gap: 8px;
  color: #1f2329;
  &:hover {
    background-color: #f5f7fa;
  }
`;

const NodeLabel = styled.div`
  min-width: 0;
  flex: 1;
`;

const NodeTitle = styled.div`
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 500;
  line-height: 18px;
`;

const NodeMeta = styled.div`
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #646a73;
  font-size: 11px;
  line-height: 16px;
`;

const NodeIcon = styled.div`
  width: 18px;
  height: 18px;
  border-radius: 5px;
  background: #eef1f6;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-top: 1px;
`;

const GroupTitle = styled.div`
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 10px 4px 4px;
  color: #646a73;
  font-size: 11px;
  font-weight: 600;
`;

const SearchWrap = styled.div`
  position: sticky;
  top: 0;
  z-index: 1;
  padding: 6px 4px 8px;
  background: #fff;
`;

const EmptyText = styled.div`
  padding: 24px 8px;
  color: #8f959e;
  font-size: 12px;
  text-align: center;
`;

interface NodeProps {
  type: string;
  label: string;
  icon?: string;
  description?: string;
  disabledReason?: string;
  onClick: React.MouseEventHandler<HTMLDivElement>;
  disabled: boolean;
}

function Node(props: NodeProps) {
  return (
    <NodeWrap
      data-testid={`demo-free-node-list-${props.label}`}
      onClick={props.disabled ? undefined : props.onClick}
      style={props.disabled ? { cursor: 'not-allowed', opacity: 0.55 } : {}}
    >
      <NodeIcon>
        {props.icon ? (
          <img style={{ width: 10, height: 10, borderRadius: 4 }} src={props.icon} />
        ) : (
          <span style={{ width: 6, height: 6, borderRadius: 2, background: '#8f959e' }} />
        )}
      </NodeIcon>
      <NodeLabel>
        <NodeTitle>{props.label}</NodeTitle>
        <NodeMeta>{props.disabledReason || props.description || props.type}</NodeMeta>
      </NodeLabel>
    </NodeWrap>
  );
}

const NodesWrap = styled.div`
  width: 280px;
  max-height: 500px;
  overflow: auto;
  padding: 4px 6px 8px;
  &::-webkit-scrollbar {
    display: none;
  }
`;

interface NodeListProps {
  onSelect: NodePanelRenderProps['onSelect'];
  fromPort?: WorkflowPortEntity; // 从哪个端口添加 From which port to add
  containerNode?: WorkflowNodeEntity;
}

export const NodeList: FC<NodeListProps> = (props) => {
  const { onSelect, containerNode } = props;
  const context = useClientContext();
  const [keyword, setKeyword] = useState('');
  const runtime = getFlowRuntimeRegistration();
  const { bizType } = readFlowPageParams();
  const catalog = useMemo(
    () =>
      mergeComponentCatalog({
        registries: runtime.nodeRegistries,
        components: runtime.components,
        bizType,
      }),
    [runtime.nodeRegistries, runtime.components, bizType]
  );
  const groupedCatalog = useMemo(() => {
    const availableCatalog = catalog.map((item) => applyAvailability(item, context, containerNode));
    return groupComponentCatalog(filterComponentCatalog(availableCatalog, keyword));
  }, [catalog, context, containerNode, keyword]);
  const handleClick = (e: React.MouseEvent, registry: FlowNodeRegistry) => {
    const json = registry.onAdd?.(context);
    onSelect({
      nodeType: registry.type as string,
      selectEvent: e,
      nodeJSON: json,
    });
  };
  return (
    <NodesWrap>
      <SearchWrap>
        <Input
          prefix={<IconSearch />}
          size="small"
          value={keyword}
          placeholder="搜索组件"
          onChange={setKeyword}
        />
      </SearchWrap>
      {groupedCatalog.length === 0 ? (
        <EmptyText>没有匹配的组件</EmptyText>
      ) : (
        groupedCatalog.map((group) => (
          <div key={group.category}>
            <GroupTitle>
              <span>{group.title}</span>
              <span>{group.items.length}</span>
            </GroupTitle>
            {group.items.map((item) => {
              const node = (
                <Node
                  key={item.type}
                  type={item.type}
                  disabled={item.disabled}
                  disabledReason={item.disabledReason}
                  description={item.description}
                  icon={item.icon}
                  label={item.title}
                  onClick={(e) => {
                    if (item.registry) {
                      handleClick(e, item.registry);
                    }
                  }}
                />
              );
              return item.disabledReason ? (
                <Tooltip key={item.type} content={item.disabledReason}>
                  {node}
                </Tooltip>
              ) : (
                node
              );
            })}
          </div>
        ))
      )}
    </NodesWrap>
  );
};

function applyAvailability(
  item: ComponentCatalogItem,
  context: ReturnType<typeof useClientContext>,
  containerNode?: WorkflowNodeEntity
): ComponentCatalogItem {
  const registry = item.registry;
  if (!registry) {
    return item;
  }
  if (
    registry.meta.onlyInContainer &&
    registry.meta.onlyInContainer !== containerNode?.flowNodeType
  ) {
    return {
      ...item,
      disabled: true,
      disabledReason: '仅可在指定容器内添加',
    };
  }
  if (containerNode && !canContainNode(registry.type, containerNode.flowNodeType)) {
    return {
      ...item,
      disabled: true,
      disabledReason: '当前容器不支持该组件',
    };
  }
  if (!(registry.canAdd?.(context) ?? true)) {
    return {
      ...item,
      disabled: true,
      disabledReason: '当前上下文不可添加',
    };
  }
  return item;
}
