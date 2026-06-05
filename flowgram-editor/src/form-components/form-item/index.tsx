/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import React, { useCallback } from 'react';

import { DisplaySchemaTag } from '@flowgram.ai/form-materials';
import { Typography, Tooltip } from '@douyinfe/semi-ui';

import './index.css';

const { Text } = Typography;

interface FormItemProps {
  children: React.ReactNode;
  name: React.ReactNode;
  type?: string;
  required?: boolean;
  description?: string;
  labelWidth?: number;
  labelStyle?: React.CSSProperties;
  vertical?: boolean;
  style?: React.CSSProperties;
}
export function FormItem({
  children,
  name,
  required,
  description,
  type,
  labelWidth,
  labelStyle,
  vertical,
  style,
}: FormItemProps): JSX.Element {
  const fullWidthLabel = vertical && typeof name !== 'string';
  const renderTitle = useCallback(
    (showTooltip?: boolean) =>
      typeof name === 'string' ? (
        <div style={{ width: '0', display: 'flex', flex: '1' }}>
          <Text style={{ width: '100%' }} ellipsis={{ showTooltip: !!showTooltip }}>
            {name}
            {required && <span style={{ color: '#f93920', paddingLeft: '2px' }}>*</span>}
          </Text>
        </div>
      ) : (
        <div style={{ width: '100%', display: 'flex', minWidth: 0 }}>
          {name}
          {required && <span style={{ color: '#f93920', paddingLeft: '2px' }}>*</span>}
        </div>
      ),
    [name, required]
  );
  return (
    <div
      style={{
        fontSize: 12,
        marginBottom: 6,
        width: '100%',
        position: 'relative',
        display: 'flex',
        gap: 8,
        ...(vertical
          ? { flexDirection: 'column' }
          : {
              justifyContent: 'center',
              alignItems: 'center',
            }),
        ...style,
      }}
    >
      <div
        style={{
          justifyContent: 'center',
          alignItems: 'center',
          color: 'var(--semi-color-text-0)',
          width: fullWidthLabel ? '100%' : labelWidth || 118,
          minWidth: fullWidthLabel ? 0 : labelWidth || 118,
          maxWidth: fullWidthLabel ? '100%' : labelWidth || 118,
          position: 'relative',
          display: 'flex',
          columnGap: 4,
          flexShrink: 0,
          ...labelStyle,
        }}
      >
        {type && <DisplaySchemaTag value={{ type }} />}
        {description ? <Tooltip content={description}>{renderTitle()}</Tooltip> : renderTitle(true)}
      </div>

      <div
        style={{
          flexGrow: 1,
          minWidth: 0,
        }}
      >
        {children}
      </div>
    </div>
  );
}
