/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { DockedPanelLayer } from '@flowgram.ai/panel-manager-plugin';
import { EditorRenderer, FreeLayoutEditorProvider } from '@flowgram.ai/free-layout-editor';

import '@flowgram.ai/free-layout-editor/index.css';
import './styles/index.css';
import { FlowDocumentJSON, FlowNodeRegistry } from './typings';
import { nodeRegistries } from './nodes';
import { initialData } from './initial-data';
import { useEditorProps } from './hooks';
import { SaveProvider } from './components/tools/save-context';

export interface EditorProps {
  data?: FlowDocumentJSON;
  registries?: FlowNodeRegistry[];
  readonly?: boolean;
  onSave?: (data: FlowDocumentJSON) => void;
}

export const Editor = ({
  data = initialData,
  registries = nodeRegistries,
  readonly,
  onSave,
}: EditorProps) => {
  const editorProps = useEditorProps(data, registries, {
    readonly,
    onSave,
  });
  return (
    <div className="doc-free-feature-overview">
      <FreeLayoutEditorProvider {...editorProps}>
        <SaveProvider value={onSave}>
          <div className="demo-container">
            <DockedPanelLayer>
              <EditorRenderer className="demo-editor" />
            </DockedPanelLayer>
          </div>
        </SaveProvider>
      </FreeLayoutEditorProvider>
    </div>
  );
};
