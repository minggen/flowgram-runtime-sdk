/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { Field } from '@flowgram.ai/free-layout-editor';
import { IFlowTemplateValue, JsonEditorWithVariables } from '@flowgram.ai/form-materials';

import { useNodeRenderContext } from '../../../hooks';
import { FormItem } from '../../../form-components';
import { MULTILINE_EDITOR_OPTIONS } from './constants';

export function Headers() {
  const { readonly } = useNodeRenderContext();

  return (
    <FormItem name="headers" type="object" vertical>
      <Field<IFlowTemplateValue> name="headersText">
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
    </FormItem>
  );
}
