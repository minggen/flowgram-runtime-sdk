/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { FC, useMemo, useState } from 'react';

import classnames from 'classnames';
import { NodeReport, Snapshot, WorkflowStatus } from '@flowgram.ai/runtime-interface';
import { Tag, Button, Select, Tabs } from '@douyinfe/semi-ui';
import { IconSpin } from '@douyinfe/semi-icons';

import { NodeStatusHeader } from '../header';
import { NodeStatusGroup } from '../group';
import { IconWarningFill } from '../../../../assets/icon-warning';
import { IconSuccessFill } from '../../../../assets/icon-success';

import styles from './index.module.less';

interface NodeStatusRenderProps {
  report: NodeReport;
}

interface LoopSnapshot extends Snapshot {
  loopID?: string;
  loopIteration?: number;
  loopItem?: unknown;
}

const msToSeconds = (ms: number): string => (ms / 1000).toFixed(2) + 's';
const displayCount = 6;
const allIterationsKey = 'all';

export const NodeStatusRender: FC<NodeStatusRenderProps> = ({ report }) => {
  const { status: nodeStatus } = report;
  const [currentSnapshotIndex, setCurrentSnapshotIndex] = useState(0);
  const [activeIterationKey, setActiveIterationKey] = useState(allIterationsKey);

  const snapshots = (report.snapshots || []) as LoopSnapshot[];
  const currentSnapshot = snapshots[currentSnapshotIndex] || snapshots[0];
  const loopIterations = useMemo(() => {
    const iterationKeys: number[] = [];
    const visited = new Set<number>();
    snapshots.forEach((snapshot) => {
      if (typeof snapshot.loopIteration !== 'number' || visited.has(snapshot.loopIteration)) {
        return;
      }
      visited.add(snapshot.loopIteration);
      iterationKeys.push(snapshot.loopIteration);
    });
    return iterationKeys;
  }, [snapshots]);

  // 节点 5 个状态
  const isNodePending = nodeStatus === WorkflowStatus.Pending;
  const isNodeProcessing = nodeStatus === WorkflowStatus.Processing;
  const isNodeFailed = nodeStatus === WorkflowStatus.Failed;
  const isNodeSucceed = nodeStatus === WorkflowStatus.Succeeded;
  const isNodeCancelled = nodeStatus === WorkflowStatus.Cancelled;

  const tagColor = useMemo(() => {
    if (isNodeSucceed) {
      return styles.nodeStatusSucceed;
    }
    if (isNodeFailed) {
      return styles.nodeStatusFailed;
    }
    if (isNodeProcessing) {
      return styles.nodeStatusProcessing;
    }
  }, [isNodeSucceed, isNodeFailed, isNodeProcessing]);

  const renderIcon = () => {
    if (isNodeProcessing) {
      return <IconSpin spin className={classnames(styles.icon, styles.processing)} />;
    }
    if (isNodeSucceed) {
      return <IconSuccessFill />;
    }
    return <IconWarningFill className={classnames(tagColor, styles.round)} />;
  };
  const renderDesc = () => {
    const getDesc = () => {
      if (isNodeProcessing) {
        return '运行中';
      } else if (isNodePending) {
        return '未运行';
      } else if (isNodeSucceed) {
        return '成功';
      } else if (isNodeFailed) {
        return '失败';
      } else if (isNodeCancelled) {
        return '已取消';
      }
    };

    const desc = getDesc();

    return desc ? <p className={styles.desc}>{desc}</p> : null;
  };
  const renderCost = () => (
    <Tag size="small" className={tagColor}>
      {msToSeconds(report.timeCost)}
    </Tag>
  );

  const renderLoopTabs = () => {
    if (loopIterations.length <= 1) {
      return null;
    }

    return (
      <Tabs
        type="button"
        size="small"
        activeKey={activeIterationKey}
        className={styles.loopTabs}
        onChange={(key) => {
          const nextKey = String(key);
          setActiveIterationKey(nextKey);
          if (nextKey === allIterationsKey) {
            setCurrentSnapshotIndex(0);
            return;
          }
          const iteration = Number(nextKey);
          const nextSnapshotIndex = snapshots.findIndex(
            (snapshot) => snapshot.loopIteration === iteration
          );
          setCurrentSnapshotIndex(nextSnapshotIndex >= 0 ? nextSnapshotIndex : 0);
        }}
      >
        <Tabs.TabPane tab="全部" itemKey={allIterationsKey} />
        {loopIterations.map((iteration) => (
          <Tabs.TabPane
            key={iteration}
            tab={`第 ${iteration + 1} 次`}
            itemKey={String(iteration)}
          />
        ))}
      </Tabs>
    );
  };

  const renderSnapshotNavigation = () => {
    const visibleSnapshots =
      activeIterationKey === allIterationsKey
        ? snapshots.map((_, index) => index)
        : snapshots
            .map((snapshot, index) =>
              snapshot.loopIteration === Number(activeIterationKey) ? index : -1
            )
            .filter((index) => index >= 0);

    if (visibleSnapshots.length <= 1) {
      return null;
    }

    const count = <p className={styles.count}>共 {visibleSnapshots.length} 次</p>;

    if (visibleSnapshots.length <= displayCount) {
      return (
        <>
          {count}
          <div className={styles.snapshotNavigation}>
            {visibleSnapshots.map((snapshotIndex, index) => (
              <Button
                key={snapshotIndex}
                size="small"
                type={currentSnapshotIndex === snapshotIndex ? 'primary' : 'tertiary'}
                onClick={() => setCurrentSnapshotIndex(snapshotIndex)}
                className={classnames(styles.snapshotButton, {
                  [styles.active]: currentSnapshotIndex === snapshotIndex,
                  [styles.inactive]: currentSnapshotIndex !== snapshotIndex,
                })}
              >
                {index + 1}
              </Button>
            ))}
          </div>
        </>
      );
    }

    // 超过5个时，前5个显示为按钮，剩余的放在下拉选择中
    return (
      <>
        {count}
        <div className={styles.snapshotNavigation}>
          {visibleSnapshots.slice(0, displayCount).map((snapshotIndex, index) => (
            <Button
              key={snapshotIndex}
              size="small"
              type="tertiary"
              onClick={() => setCurrentSnapshotIndex(snapshotIndex)}
              className={classnames(styles.snapshotButton, {
                [styles.active]: currentSnapshotIndex === snapshotIndex,
                [styles.inactive]: currentSnapshotIndex !== snapshotIndex,
              })}
            >
              {index + 1}
            </Button>
          ))}
          <Select
            value={
              visibleSnapshots.indexOf(currentSnapshotIndex) >= displayCount
                ? currentSnapshotIndex
                : undefined
            }
            onChange={(value) => setCurrentSnapshotIndex(value as number)}
            className={classnames(styles.snapshotSelect, {
              [styles.active]: visibleSnapshots.indexOf(currentSnapshotIndex) >= displayCount,
              [styles.inactive]: visibleSnapshots.indexOf(currentSnapshotIndex) < displayCount,
            })}
            size="small"
            placeholder="Select"
          >
            {visibleSnapshots.slice(displayCount).map((snapshotIndex, index) => {
              const actualIndex = index + displayCount;
              return (
                <Select.Option key={snapshotIndex} value={snapshotIndex}>
                  {actualIndex + 1}
                </Select.Option>
              );
            })}
          </Select>
        </div>
      </>
    );
  };

  if (!report) {
    return null;
  }

  return (
    <NodeStatusHeader
      header={
        <>
          {renderIcon()}
          {renderDesc()}
          {renderCost()}
        </>
      }
    >
      <div className={styles.container}>
        {isNodeFailed && currentSnapshot?.error && (
          <div className={styles.error}>{currentSnapshot.error}</div>
        )}
        {renderLoopTabs()}
        {renderSnapshotNavigation()}
        <NodeStatusGroup title="Inputs" data={currentSnapshot?.inputs} />
        <NodeStatusGroup title="Outputs" data={currentSnapshot?.outputs} />
        <NodeStatusGroup title="Branch" data={currentSnapshot?.branch} optional />
        <NodeStatusGroup title="Data" data={currentSnapshot?.data} optional />
      </div>
    </NodeStatusHeader>
  );
};
