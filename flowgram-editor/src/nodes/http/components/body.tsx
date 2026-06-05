/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { Field } from '@flowgram.ai/free-layout-editor';
import {
  IFlowRefValue,
  IFlowTemplateValue,
  IFlowValue,
  InputsValues,
  JsonEditorWithVariables,
  PromptEditorWithVariables,
  VariableSelector,
} from '@flowgram.ai/form-materials';
import { Select } from '@douyinfe/semi-ui';

import { useNodeRenderContext } from '../../../hooks';
import { FormItem } from '../../../form-components';

const BODY_TYPE_OPTIONS = [
  {
    label: 'None',
    value: 'none',
  },
  {
    label: 'JSON',
    value: 'JSON',
  },
  {
    label: 'Raw Text',
    value: 'raw-text',
  },
  {
    label: 'Form Data',
    value: 'form-data',
  },
  {
    label: 'x-www-form-urlencoded',
    value: 'x-www-form-urlencoded',
  },
];

export function Body() {
  const { readonly } = useNodeRenderContext();

  const renderBodyEditor = (bodyType: string) => {
    switch (bodyType) {
      case 'JSON':
        return (
          <Field<IFlowTemplateValue> name="body.json">
            {({ field }) => (
              <JsonEditorWithVariables
                value={field.value?.content}
                readonly={readonly}
                activeLinePlaceholder="use var by '@'"
                onChange={(value) => {
                  field.onChange({ type: 'template', content: value });
                }}
              />
            )}
          </Field>
        );
      case 'raw-text':
        return (
          <Field<IFlowTemplateValue> name="body.rawText">
            {({ field }) => (
              <PromptEditorWithVariables
                disableMarkdownHighlight
                readonly={readonly}
                style={{ flexGrow: 1 }}
                placeholder="Input raw text, use var by '{'"
                onChange={(value) => {
                  field.onChange(value!);
                }}
              />
            )}
          </Field>
        );
      case 'form-data':
        return (
          <Field<Record<string, IFlowValue | undefined> | undefined> name="body.formDataValues">
            {({ field }) => (
              <InputsValues
                value={field.value}
                onChange={(value) => field.onChange(value)}
                readonly={readonly}
              />
            )}
          </Field>
        );
      case 'x-www-form-urlencoded':
        return (
          <Field<
            Record<string, IFlowValue | undefined> | undefined
          > name="body.xWwwFormUrlencodedValues">
            {({ field }) => (
              <InputsValues
                value={field.value}
                onChange={(value) => field.onChange(value)}
                readonly={readonly}
              />
            )}
          </Field>
        );
      default:
        return null;
    }
  };

  return (
    <Field<string> name="body.bodyType" defaultValue="JSON">
      {({ field }) => (
        <div style={{ marginTop: 5 }}>
          <FormItem name="Body" vertical type="object">
            <Select
              value={field.value}
              onChange={(value) => {
                field.onChange(value as string);
              }}
              style={{ width: '100%', marginBottom: 10 }}
              disabled={readonly}
              size="small"
              optionList={BODY_TYPE_OPTIONS}
            />
            <Field<{ mode?: 'fields' | 'ref'; ref?: IFlowRefValue } | undefined> name="body.source">
              {({ field: sourceField }) => {
                const mode = sourceField.value?.mode || 'fields';
                return (
                  <>
                    <Select
                      value={mode}
                      onChange={(value) =>
                        sourceField.onChange({
                          ...sourceField.value,
                          mode: value as 'fields' | 'ref',
                        })
                      }
                      style={{ width: '100%', marginBottom: 10 }}
                      disabled={readonly || field.value === 'none'}
                      size="small"
                    >
                      <Select.Option value="fields">By fields</Select.Option>
                      <Select.Option value="ref">Object ref</Select.Option>
                    </Select>
                    {mode === 'ref' && field.value !== 'none' ? (
                      <Field<IFlowRefValue | undefined> name="body.source.ref">
                        {({ field: refField }) => (
                          <VariableSelector
                            value={refField.value?.content}
                            onChange={(content) => refField.onChange({ type: 'ref', content })}
                            readonly={readonly}
                            includeSchema={{ type: 'object' }}
                            style={{ width: '100%' }}
                          />
                        )}
                      </Field>
                    ) : (
                      renderBodyEditor(field.value)
                    )}
                  </>
                );
              }}
            </Field>
          </FormItem>
        </div>
      )}
    </Field>
  );
}
