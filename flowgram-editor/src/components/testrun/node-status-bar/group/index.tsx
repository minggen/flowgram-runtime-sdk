/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { FC, MouseEvent, useState } from 'react';

import classNames from 'classnames';
import { IconButton, Tag, Toast, Tooltip } from '@douyinfe/semi-ui';
import { IconCopy, IconExpand, IconSmallTriangleDown } from '@douyinfe/semi-icons';

import { formatCopyText } from '../viewer/value-utils';
import { DataPreviewModal, DataStructureViewer } from '../viewer';

import styles from './index.module.less';

interface NodeStatusGroupProps {
  title: string;
  data: unknown;
  optional?: boolean;
  disableCollapse?: boolean;
}

const isObjectHasContent = (obj: any = {}): boolean => obj && Object.keys(obj).length > 0;

const copyData = (data: unknown) => {
  navigator.clipboard.writeText(formatCopyText(data));
  Toast.success('已复制');
};

const stopNodeEvent = (event: MouseEvent) => {
  event.stopPropagation();
};

export const NodeStatusGroup: FC<NodeStatusGroupProps> = ({
  title,
  data,
  optional = false,
  disableCollapse = false,
}) => {
  const hasContent = isObjectHasContent(data);
  const [isExpanded, setIsExpanded] = useState(true);
  const [isPreviewVisible, setIsPreviewVisible] = useState(false);

  if (optional && !hasContent) {
    return null;
  }

  return (
    <>
      <div
        className={styles['node-status-group']}
        onClick={() => hasContent && !disableCollapse && setIsExpanded(!isExpanded)}
      >
        {!disableCollapse && (
          <IconSmallTriangleDown
            className={classNames(styles['node-status-group-icon'], {
              [styles['node-status-group-icon-expanded']]: isExpanded && hasContent,
            })}
          />
        )}
        <span>{title}:</span>
        {!hasContent && (
          <Tag size="small" className={styles['node-status-group-tag']}>
            null
          </Tag>
        )}
        {hasContent && (
          <div className={styles['node-status-group-tools']}>
            <Tooltip content="弹窗查看">
              <IconButton
                theme="borderless"
                type="tertiary"
                size="small"
                icon={<IconExpand />}
                onMouseDown={stopNodeEvent}
                onClick={(event) => {
                  event.stopPropagation();
                  setIsPreviewVisible(true);
                }}
              />
            </Tooltip>
            <Tooltip content="复制">
              <IconButton
                theme="borderless"
                type="tertiary"
                size="small"
                icon={<IconCopy />}
                onMouseDown={stopNodeEvent}
                onClick={(event) => {
                  event.stopPropagation();
                  copyData(data);
                }}
              />
            </Tooltip>
          </div>
        )}
      </div>
      {hasContent && isExpanded ? <DataStructureViewer data={data} previewTitle={title} /> : null}
      <DataPreviewModal
        title={title}
        data={data}
        visible={isPreviewVisible}
        onClose={() => setIsPreviewVisible(false)}
      />
    </>
  );
};
