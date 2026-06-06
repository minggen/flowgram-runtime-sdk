/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { Field } from '@flowgram.ai/free-layout-editor';
import {
  IFlowTemplateValue,
  JsonEditorWithVariables,
  PromptEditorWithVariables,
} from '@flowgram.ai/form-materials';
import { Select } from '@douyinfe/semi-ui';

import { useNodeRenderContext } from '../../../hooks';
import { FormItem } from '../../../form-components';
import { applyContentTypeHeader, EMPTY_TEMPLATE, MULTILINE_EDITOR_OPTIONS } from './constants';

const BODY_TYPE_OPTIONS = [
  {
    label: '无',
    value: 'none',
  },
  {
    label: 'JSON (Content-Type: application/json)',
    value: 'JSON',
  },
  {
    label: '原始文本 (Content-Type: text/plain)',
    value: 'raw-text',
  },
  {
    label: '表单数据 (Content-Type: multipart/form-data)',
    value: 'form-data',
  },
  {
    label: '表单 URL 编码 (Content-Type: application/x-www-form-urlencoded)',
    value: 'x-www-form-urlencoded',
  },
];

export function Body() {
  const { readonly } = useNodeRenderContext();

  const renderBodyEditor = (bodyType: string) => {
    switch (bodyType) {
      case 'JSON':
        return (
          <Field<IFlowTemplateValue> name="body.content">
            {({ field }) => (
              <JsonEditorWithVariables
                value={field.value?.content}
                readonly={readonly}
                options={MULTILINE_EDITOR_OPTIONS}
                activeLinePlaceholder="输入 @ 引用变量"
                onChange={(value) => {
                  field.onChange({ type: 'template', content: value });
                }}
              />
            )}
          </Field>
        );
      case 'raw-text':
        return (
          <Field<IFlowTemplateValue> name="body.content">
            {({ field }) => (
              <PromptEditorWithVariables
                disableMarkdownHighlight
                readonly={readonly}
                style={{ flexGrow: 1 }}
                options={MULTILINE_EDITOR_OPTIONS}
                placeholder="输入原始文本，可使用 { 引用变量"
                value={field.value}
                onChange={(value) => {
                  field.onChange(value || EMPTY_TEMPLATE);
                }}
              />
            )}
          </Field>
        );
      case 'form-data':
      case 'x-www-form-urlencoded':
        return (
          <Field<IFlowTemplateValue> name="body.content">
            {({ field }) => (
              <JsonEditorWithVariables
                value={field.value?.content}
                readonly={readonly}
                options={MULTILINE_EDITOR_OPTIONS}
                activeLinePlaceholder="输入 @ 引用变量"
                onChange={(value) => field.onChange({ type: 'template', content: value })}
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
        <Field<IFlowTemplateValue> name="headersText">
          {({ field: headersField }) => (
            <div style={{ marginTop: 5 }}>
              <FormItem name="Body" vertical type="object">
                <Select
                  value={field.value}
                  onChange={(value) => {
                    const bodyType = value as string;
                    field.onChange(bodyType);
                    headersField.onChange(applyContentTypeHeader(headersField.value, bodyType));
                  }}
                  style={{ width: '100%', marginBottom: 10 }}
                  disabled={readonly}
                  size="small"
                  optionList={BODY_TYPE_OPTIONS}
                />
                {renderBodyEditor(field.value)}
              </FormItem>
            </div>
          )}
        </Field>
      )}
    </Field>
  );
}
