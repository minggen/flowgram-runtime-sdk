/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { useLayoutEffect, useState } from 'react';

import { nanoid } from 'nanoid';
import { Field, FieldArray, I18n, WorkflowNodePortsData } from '@flowgram.ai/free-layout-editor';
import {
  ConditionOpConfigs,
  ConditionPresetOp,
  ConditionProvider,
  ConditionRow,
  ConditionRowValueType,
} from '@flowgram.ai/form-materials';
import { Button, Input, Select, Space } from '@douyinfe/semi-ui';
import {
  IconCrossCircleStroked,
  IconDelete,
  IconEditStroked,
  IconPlus,
} from '@douyinfe/semi-icons';

import { useNodeRenderContext, useIsSidebar } from '../../../hooks';
import { Feedback, FormItem } from '../../../form-components';
import { ConditionBranch, ConditionBranchLogic, ConditionPort } from './styles';

const CONDITION_OPS_ZH: ConditionOpConfigs = {
  [ConditionPresetOp.EQ]: {
    label: '等于',
    abbreviation: '等于',
  },
  [ConditionPresetOp.NEQ]: {
    label: '不等于',
    abbreviation: '不等于',
  },
  [ConditionPresetOp.GT]: {
    label: '大于',
    abbreviation: '大于',
  },
  [ConditionPresetOp.GTE]: {
    label: '大于等于',
    abbreviation: '大于等于',
  },
  [ConditionPresetOp.LT]: {
    label: '小于',
    abbreviation: '小于',
  },
  [ConditionPresetOp.LTE]: {
    label: '小于等于',
    abbreviation: '小于等于',
  },
  [ConditionPresetOp.IN]: {
    label: '属于',
    abbreviation: '属于',
  },
  [ConditionPresetOp.NIN]: {
    label: '不属于',
    abbreviation: '不属于',
  },
  [ConditionPresetOp.CONTAINS]: {
    label: '包含',
    abbreviation: '包含',
  },
  [ConditionPresetOp.NOT_CONTAINS]: {
    label: '不包含',
    abbreviation: '不包含',
  },
  [ConditionPresetOp.IS_EMPTY]: {
    label: '为空',
    abbreviation: '为空',
    rightDisplay: '空',
  },
  [ConditionPresetOp.IS_NOT_EMPTY]: {
    label: '不为空',
    abbreviation: '不为空',
    rightDisplay: '空',
  },
  [ConditionPresetOp.IS_TRUE]: {
    label: '为真',
    abbreviation: '为真',
    rightDisplay: '真',
  },
  [ConditionPresetOp.IS_FALSE]: {
    label: '为假',
    abbreviation: '为假',
    rightDisplay: '假',
  },
};

interface ConditionValue {
  key: string;
  value?: ConditionRowValueType;
}

interface BranchItem {
  key: string;
  name?: string;
  logic: string; // 'and' | 'or'
  conditions: ConditionValue[];
}

function BranchNameEditor({
  value,
  fallback,
  readonly,
  onChange,
}: {
  value?: string;
  fallback: string;
  readonly?: boolean;
  onChange: (value: string) => void;
}) {
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(value || fallback);
  const label = value || fallback;
  const commit = () => {
    const next = draft.trim() || fallback;
    onChange(next);
    setDraft(next);
    setEditing(false);
  };

  if (editing && !readonly) {
    return (
      <Input
        autoFocus
        size="small"
        value={draft}
        style={{ width: '100%' }}
        onBlur={commit}
        onChange={setDraft}
        onEnterPress={commit}
      />
    );
  }

  return (
    <span
      style={{ display: 'inline-flex', alignItems: 'center', gap: 4, minWidth: 0, width: '100%' }}
      onDoubleClick={() => !readonly && setEditing(true)}
    >
      <span
        style={{
          flex: '0 1 auto',
          minWidth: 0,
          maxWidth: 'calc(100% - 28px)',
          overflow: 'hidden',
          textOverflow: 'ellipsis',
          whiteSpace: 'nowrap',
        }}
      >
        {label}
      </span>
      {!readonly && (
        <Button
          size="small"
          theme="borderless"
          style={{ flexShrink: 0 }}
          icon={<IconEditStroked />}
          onClick={() => {
            setDraft(label);
            setEditing(true);
          }}
        />
      )}
    </span>
  );
}

export function ConditionInputs() {
  const { node, readonly } = useNodeRenderContext();
  const isSidebar = useIsSidebar();

  useLayoutEffect(() => {
    window.requestAnimationFrame(() => {
      node.getData<WorkflowNodePortsData>(WorkflowNodePortsData).updateDynamicPorts();
    });
  }, [node]);

  return (
    <ConditionProvider ops={CONDITION_OPS_ZH}>
      <FieldArray name="branch">
        {({ field: conditions }) => (
          <>
            {conditions.map((branch, index) => (
              <Field<BranchItem> name={branch.name} key={branch.name}>
                {({ field, fieldState }) => (
                  <FormItem
                    type="boolean"
                    labelWidth={280}
                    name={
                      <BranchNameEditor
                        value={field.value.name}
                        fallback={I18n.t(`分支 ${index + 1}`)}
                        readonly={readonly}
                        onChange={(name) =>
                          field.onChange({
                            ...field.value,
                            name,
                          })
                        }
                      />
                    }
                    vertical
                    required={index === 0}
                  >
                    <ConditionBranch>
                      {field.value.conditions.length > 1 && (
                        <ConditionBranchLogic>
                          <Select
                            size="small"
                            value={field.value.logic}
                            style={{ backgroundColor: 'var(--semi-color-bg-0)' }}
                            onChange={(v) =>
                              field.onChange({
                                ...field.value,
                                logic: (v as string) ?? 'and',
                              })
                            }
                          >
                            <Select.Option value="and">{I18n.t('且')}</Select.Option>
                            <Select.Option value="or">{I18n.t('或')}</Select.Option>
                          </Select>
                        </ConditionBranchLogic>
                      )}
                      <div style={{ flex: 1 }}>
                        {field.value.conditions.map((condition, childIndex) => (
                          <Field<ConditionValue>
                            name={`${field.name}.conditions.${childIndex}`}
                            key={condition.key}
                          >
                            {({ field: conditionField }) => (
                              <Space align="center" style={{ padding: '6px 0', width: '100%' }}>
                                <div style={{ flex: 1 }}>
                                  <ConditionRow
                                    readonly={readonly}
                                    value={conditionField.value.value}
                                    onChange={(v) => {
                                      conditionField.onChange({
                                        value: v,
                                        key: conditionField.value.key,
                                      });
                                    }}
                                  />
                                </div>
                                {/*remove current branch condition*/}
                                {isSidebar && !readonly && (
                                  <Button
                                    theme="borderless"
                                    disabled={field.value?.conditions.length === 1}
                                    icon={<IconCrossCircleStroked />}
                                    onClick={() =>
                                      field.onChange({
                                        ...field.value,
                                        conditions: field.value.conditions.filter(
                                          (i: ConditionValue) => i.key !== condition.key
                                        ),
                                      })
                                    }
                                  />
                                )}
                              </Space>
                            )}
                          </Field>
                        ))}
                      </div>

                      <ConditionPort data-port-id={field.value.key} data-port-type="output" />
                    </ConditionBranch>

                    {/* remove current branch and add new condition*/}
                    {isSidebar && !readonly && (
                      <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
                        <Button
                          size="small"
                          theme="borderless"
                          icon={<IconPlus />}
                          onClick={() => {
                            field.onChange({
                              ...field.value,
                              conditions: [
                                ...field.value.conditions,
                                {
                                  key: `condition_${nanoid(6)}`,
                                  value: {},
                                },
                              ],
                            });
                          }}
                        >
                          {I18n.t('添加条件')}
                        </Button>
                        <Button
                          disabled={conditions.value?.length === 1}
                          size="small"
                          theme="borderless"
                          icon={<IconDelete />}
                          onClick={() => conditions.remove(index)}
                        >
                          {I18n.t('删除分支')}
                        </Button>
                      </div>
                    )}
                    <Feedback errors={fieldState?.errors} invalid={fieldState?.invalid} />
                  </FormItem>
                )}
              </Field>
            ))}

            {/*  else */}
            <FormItem name={I18n.t('默认分支')} type="boolean" required={true} labelWidth={100}>
              <ConditionPort data-port-id="else" data-port-type="output" />
            </FormItem>

            {!readonly && (
              <div>
                <Button
                  theme="borderless"
                  icon={<IconPlus />}
                  onClick={() =>
                    conditions.append({
                      key: `branch_${nanoid(6)}`,
                      name: I18n.t(`分支 ${(conditions.value?.length || 0) + 1}`),
                      logic: 'and',
                      conditions: [
                        {
                          key: `condition_${nanoid(6)}`,
                          value: {},
                        },
                      ],
                    })
                  }
                >
                  {I18n.t('添加分支')}
                </Button>
              </div>
            )}
          </>
        )}
      </FieldArray>
    </ConditionProvider>
  );
}
