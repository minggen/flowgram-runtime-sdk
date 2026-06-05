/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { Field } from '@flowgram.ai/free-layout-editor';
import {
  DisplayInputsValues,
  IFlowRefValue,
  IFlowValue,
  InputsValues,
  VariableSelector,
} from '@flowgram.ai/form-materials';
import { Select, Typography } from '@douyinfe/semi-ui';

import { useIsSidebar, useNodeRenderContext } from '../../../hooks';
import { FormItem } from '../../../form-components';

const { Text } = Typography;

interface ObjectSourceInputProps {
  label: string;
  sourceName: string;
  valuesName: string;
}

export function ObjectSourceInput({ label, sourceName, valuesName }: ObjectSourceInputProps) {
  const { readonly } = useNodeRenderContext();
  const isSidebar = useIsSidebar();

  if (!isSidebar) {
    return (
      <FormItem name={label} type="object" vertical>
        <Field<{ mode?: 'fields' | 'ref'; ref?: IFlowRefValue } | undefined> name={sourceName}>
          {({ field: sourceField }) =>
            sourceField.value?.mode === 'ref' ? (
              <Text size="small">Ref: {sourceField.value.ref?.content?.join('.') || '-'}</Text>
            ) : (
              <Field<Record<string, IFlowValue | undefined> | undefined> name={valuesName}>
                {({ field }) => <DisplayInputsValues value={field.value} />}
              </Field>
            )
          }
        </Field>
      </FormItem>
    );
  }

  return (
    <FormItem name={label} type="object" vertical>
      <Field<{ mode?: 'fields' | 'ref'; ref?: IFlowRefValue } | undefined> name={sourceName}>
        {({ field: sourceField }) => {
          const mode = sourceField.value?.mode || 'fields';
          return (
            <>
              <Select
                size="small"
                value={mode}
                disabled={readonly}
                style={{ width: '100%', marginBottom: 8 }}
                onChange={(value) =>
                  sourceField.onChange({
                    ...sourceField.value,
                    mode: value as 'fields' | 'ref',
                  })
                }
              >
                <Select.Option value="fields">By fields</Select.Option>
                <Select.Option value="ref">Object ref</Select.Option>
              </Select>
              {mode === 'ref' ? (
                <Field<IFlowRefValue | undefined> name={`${sourceName}.ref`}>
                  {({ field }) => (
                    <VariableSelector
                      value={field.value?.content}
                      onChange={(content) => field.onChange({ type: 'ref', content })}
                      readonly={readonly}
                      includeSchema={{ type: 'object' }}
                      style={{ width: '100%' }}
                    />
                  )}
                </Field>
              ) : (
                <Field<Record<string, IFlowValue | undefined> | undefined> name={valuesName}>
                  {({ field }) => (
                    <InputsValues
                      value={field.value}
                      onChange={(value) => field.onChange(value)}
                      readonly={readonly}
                    />
                  )}
                </Field>
              )}
            </>
          );
        }}
      </Field>
    </FormItem>
  );
}
