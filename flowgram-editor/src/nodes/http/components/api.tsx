/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { Field } from '@flowgram.ai/free-layout-editor';
import { IFlowTemplateValue, PromptEditorWithVariables } from '@flowgram.ai/form-materials';
import { Select } from '@douyinfe/semi-ui';

import { useNodeRenderContext } from '../../../hooks';
import { FormItem } from '../../../form-components';
import { applyContentTypeHeader, EMPTY_JSON_TEMPLATE, EMPTY_TEMPLATE } from './constants';

const methodAllowsDefaultBody = (method: string) =>
  ['POST', 'PUT', 'PATCH'].includes(method.toUpperCase());

export function Api() {
  const { readonly } = useNodeRenderContext();

  return (
    <div>
      <FormItem name="API" required vertical type="string">
        <div style={{ display: 'flex', gap: 5 }}>
          <Field<string> name="api.method" defaultValue="GET">
            {({ field }) => (
              <Field<IFlowTemplateValue> name="headersText">
                {({ field: headersField }) => (
                  <Field<string> name="body.bodyType">
                    {({ field: bodyTypeField }) => (
                      <Field<IFlowTemplateValue> name="body.content">
                        {({ field: bodyContentField }) => (
                          <Select
                            value={field.value}
                            onChange={(value) => {
                              const method = value as string;
                              field.onChange(method);
                              if (methodAllowsDefaultBody(method)) {
                                bodyTypeField.onChange('JSON');
                                headersField.onChange(
                                  applyContentTypeHeader(headersField.value, 'JSON')
                                );
                                if (!bodyContentField.value?.content?.trim()) {
                                  bodyContentField.onChange(EMPTY_JSON_TEMPLATE);
                                }
                              } else if (method === 'GET' || method === 'HEAD') {
                                bodyTypeField.onChange('none');
                                bodyContentField.onChange(EMPTY_TEMPLATE);
                                headersField.onChange(
                                  applyContentTypeHeader(headersField.value, 'none')
                                );
                              }
                            }}
                            style={{ width: 85, maxWidth: 85, minWidth: 85 }}
                            size="small"
                            disabled={readonly}
                            optionList={[
                              { label: 'GET', value: 'GET' },
                              { label: 'POST', value: 'POST' },
                              { label: 'PUT', value: 'PUT' },
                              { label: 'DELETE', value: 'DELETE' },
                              { label: 'PATCH', value: 'PATCH' },
                              { label: 'HEAD', value: 'HEAD' },
                            ]}
                          />
                        )}
                      </Field>
                    )}
                  </Field>
                )}
              </Field>
            )}
          </Field>

          <Field<IFlowTemplateValue> name="api.url">
            {({ field }) => (
              <PromptEditorWithVariables
                disableMarkdownHighlight
                readonly={readonly}
                style={{ flexGrow: 1 }}
                placeholder="输入 URL，可使用 { 引用变量"
                value={field.value}
                onChange={(value) => {
                  field.onChange(value!);
                }}
              />
            )}
          </Field>
        </div>
      </FormItem>
    </div>
  );
}
