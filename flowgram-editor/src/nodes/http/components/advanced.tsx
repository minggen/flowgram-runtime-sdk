/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { useState } from 'react';

import { Field } from '@flowgram.ai/free-layout-editor';
import { TypeScriptCodeEditor } from '@flowgram.ai/form-materials';
import { Button, Modal, Tabs } from '@douyinfe/semi-ui';
import { IconSettingStroked } from '@douyinfe/semi-icons';

import { useNodeRenderContext } from '../../../hooks';

const editorTipStyle = {
  fontSize: 12,
  color: 'var(--semi-color-text-2)',
  marginBottom: 8,
};

const MULTILINE_EDITOR_OPTIONS = {
  minHeight: 120,
};

export function Advanced() {
  const { readonly } = useNodeRenderContext();
  const [visible, setVisible] = useState(false);

  return (
    <>
      <Button block theme="light" icon={<IconSettingStroked />} onClick={() => setVisible(true)}>
        高级配置
      </Button>
      <Modal
        title="HTTP 高级配置"
        visible={visible}
        onCancel={() => setVisible(false)}
        onOk={() => setVisible(false)}
        okText="完成"
        cancelText="关闭"
        width={720}
      >
        <Tabs>
          <Tabs.TabPane itemKey="pre" tab="请求前处理">
            <div style={editorTipStyle}>
              可读取并修改 request、headers、params、body；返回 request 或直接修改 request
              均可生效。
            </div>
            <Field<string> name="advanced.preProcessScript.content">
              {({ field }) => (
                <TypeScriptCodeEditor
                  value={field.value}
                  onChange={(value) => field.onChange(value)}
                  readonly={readonly}
                  options={MULTILINE_EDITOR_OPTIONS}
                />
              )}
            </Field>
          </Tabs.TabPane>
          <Tabs.TabPane itemKey="post" tab="请求后处理">
            <div style={editorTipStyle}>
              可读取 request、response、responseJson、responseBody；用于解密、解析或重组响应。
            </div>
            <Field<string> name="advanced.postProcessScript.content">
              {({ field }) => (
                <TypeScriptCodeEditor
                  value={field.value}
                  onChange={(value) => field.onChange(value)}
                  readonly={readonly}
                  options={MULTILINE_EDITOR_OPTIONS}
                />
              )}
            </Field>
          </Tabs.TabPane>
        </Tabs>
      </Modal>
    </>
  );
}
