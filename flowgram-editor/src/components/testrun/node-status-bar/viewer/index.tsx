/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import React, { useState } from 'react';

import classnames from 'classnames';
import { Button, IconButton, Modal, Toast, Tooltip } from '@douyinfe/semi-ui';
import { IconCopy, IconExpand, IconTreeTriangleRight } from '@douyinfe/semi-icons';

import {
  formatCopyText,
  formatPreviewTitle,
  formatPreviewText,
  getCollectionSummary,
} from './value-utils';

import styles from './index.module.less';

interface DataStructureViewerProps {
  data: any;
  level?: number;
  previewTitle?: string;
}

interface TreeNodeProps {
  label: string;
  value: any;
  level: number;
  path: string;
  previewTitle: string;
  onPreview: (title: string, data: unknown) => void;
  isLast?: boolean;
}

interface DataPreviewModalProps {
  title: string;
  data: unknown;
  visible: boolean;
  onClose: () => void;
}

const copyValue = (value: unknown) => {
  navigator.clipboard.writeText(formatCopyText(value));
  Toast.success('已复制');
};

const stopNodeEvent = (event: React.MouseEvent) => {
  event.stopPropagation();
};

export const DataPreviewModal: React.FC<DataPreviewModalProps> = ({
  title,
  data,
  visible,
  onClose,
}) => (
  <Modal
    title={title}
    visible={visible}
    width="min(1280px, calc(100vw - 32px))"
    getPopupContainer={() => document.body}
    onCancel={onClose}
    footer={
      <>
        <Button onClick={() => copyValue(data)}>复制</Button>
        <Button type="primary" onClick={onClose}>
          关闭
        </Button>
      </>
    }
  >
    <div className={styles.previewModalBody}>
      <DataStructureViewer data={data} previewTitle={title} />
    </div>
  </Modal>
);

const TreeNode: React.FC<TreeNodeProps> = ({
  label,
  value,
  level,
  path,
  previewTitle,
  onPreview,
  isLast = false,
}) => {
  const [isExpanded, setIsExpanded] = useState(true);

  const handleCopy = (copyValue: unknown) => {
    navigator.clipboard.writeText(formatCopyText(copyValue));
    Toast.success('已复制');
  };

  const isExpandable = (val: any) =>
    val !== null &&
    typeof val === 'object' &&
    ((Array.isArray(val) && val.length > 0) ||
      (!Array.isArray(val) && Object.keys(val).length > 0));

  const renderPrimitiveValue = (val: any) => {
    if (val === null)
      return <span className={classnames(styles.primitiveValue, styles.null)}>null</span>;
    if (val === undefined)
      return <span className={classnames(styles.primitiveValue, styles.undefined)}>undefined</span>;

    switch (typeof val) {
      case 'string':
        return (
          <span className={styles.stringValue}>
            <span className={styles.primitiveValueQuote}>{'"'}</span>
            <span
              className={classnames(styles.primitiveValue, styles.string)}
              onDoubleClick={() => handleCopy(val)}
            >
              {formatPreviewText(val)}
            </span>
            <span className={styles.primitiveValueQuote}>{'"'}</span>
          </span>
        );
      case 'number':
        return (
          <span
            className={classnames(styles.primitiveValue, styles.number)}
            onDoubleClick={() => handleCopy(val)}
          >
            {val}
          </span>
        );
      case 'boolean':
        return (
          <span
            className={classnames(styles.primitiveValue, styles.boolean)}
            onDoubleClick={() => handleCopy(val)}
          >
            {val.toString()}
          </span>
        );
      case 'object':
        // Handle empty objects and arrays
        if (Array.isArray(val)) {
          return (
            <span className={styles.primitiveValue} onDoubleClick={() => handleCopy(val)}>
              []
            </span>
          );
        } else {
          return (
            <span className={styles.primitiveValue} onDoubleClick={() => handleCopy(val)}>
              {'{}'}
            </span>
          );
        }
      default:
        return (
          <span className={styles.primitiveValue} onDoubleClick={() => handleCopy(val)}>
            {String(val)}
          </span>
        );
    }
  };

  const renderChildren = () => {
    if (Array.isArray(value)) {
      return value.map((item, index) => (
        <TreeNode
          key={index}
          label={`${index + 1}.`}
          value={item}
          level={level + 1}
          path={`${path}[${index}]`}
          previewTitle={previewTitle}
          onPreview={onPreview}
          isLast={index === value.length - 1}
        />
      ));
    } else {
      const entries = Object.entries(value);
      return entries.map(([key, val], index) => (
        <TreeNode
          key={key}
          label={`${key}:`}
          value={val}
          level={level + 1}
          path={path ? `${path}.${key}` : key}
          previewTitle={previewTitle}
          onPreview={onPreview}
          isLast={index === entries.length - 1}
        />
      ));
    }
  };

  return (
    <div className={styles.treeNode}>
      <div className={styles.treeNodeHeader}>
        {isExpandable(value) ? (
          <button
            className={classnames(
              styles.expandButton,
              isExpanded ? styles.expanded : styles.collapsed
            )}
            onClick={() => setIsExpanded(!isExpanded)}
            title={isExpanded ? '收起字段' : '展开字段'}
          >
            <IconTreeTriangleRight />
          </button>
        ) : (
          <span className={styles.expandPlaceholder}></span>
        )}
        <span
          className={styles.nodeLabel}
          title="双击复制字段值"
          onDoubleClick={() => handleCopy(value)}
        >
          {label}
        </span>
        {isExpandable(value) ? (
          <span className={styles.nodeSummary}>{getCollectionSummary(value)}</span>
        ) : (
          <span className={styles.nodeValue}>{renderPrimitiveValue(value)}</span>
        )}
        <div className={styles.nodeTools}>
          <Tooltip content="弹窗查看">
            <IconButton
              className={styles.nodeToolButton}
              theme="borderless"
              type="tertiary"
              size="small"
              icon={<IconExpand />}
              onMouseDown={stopNodeEvent}
              onClick={(event) => {
                event.stopPropagation();
                onPreview(formatPreviewTitle(previewTitle, path), value);
              }}
            />
          </Tooltip>
          <Tooltip content="复制字段">
            <IconButton
              className={styles.nodeToolButton}
              theme="borderless"
              type="tertiary"
              size="small"
              icon={<IconCopy />}
              onMouseDown={stopNodeEvent}
              onClick={(event) => {
                event.stopPropagation();
                handleCopy(value);
              }}
            />
          </Tooltip>
        </div>
      </div>
      {isExpandable(value) && isExpanded && (
        <div className={styles.treeNodeChildren}>{renderChildren()}</div>
      )}
    </div>
  );
};

export const DataStructureViewer: React.FC<DataStructureViewerProps> = ({
  data,
  level = 0,
  previewTitle = '运行结果',
}) => {
  const [preview, setPreview] = useState<{ title: string; data: unknown }>();

  const openPreview = (title: string, previewData: unknown) => {
    setPreview({ title, data: previewData });
  };

  if (data === null || data === undefined || typeof data !== 'object') {
    return (
      <div className={styles.dataStructureViewer}>
        <TreeNode
          label="value"
          value={data}
          level={0}
          path="value"
          previewTitle={previewTitle}
          onPreview={openPreview}
        />
        <DataPreviewModal
          title={preview?.title || previewTitle}
          data={preview?.data}
          visible={Boolean(preview)}
          onClose={() => setPreview(undefined)}
        />
      </div>
    );
  }

  const entries = Object.entries(data);

  return (
    <div className={styles.dataStructureViewer}>
      {entries.map(([key, value], index) => (
        <TreeNode
          key={key}
          label={`${key}:`}
          value={value}
          level={0}
          path={key}
          previewTitle={previewTitle}
          onPreview={openPreview}
          isLast={index === entries.length - 1}
        />
      ))}
      <DataPreviewModal
        title={preview?.title || previewTitle}
        data={preview?.data}
        visible={Boolean(preview)}
        onClose={() => setPreview(undefined)}
      />
    </div>
  );
};
