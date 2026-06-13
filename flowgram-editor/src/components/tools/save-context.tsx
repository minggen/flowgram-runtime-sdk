import { createContext, useContext } from 'react';

import { FlowDocumentJSON } from '../../typings';

export type SaveHandler = (data: FlowDocumentJSON) => Promise<void> | void;

const SaveContext = createContext<SaveHandler | undefined>(undefined);

export const SaveProvider = SaveContext.Provider;

export function useSaveHandler() {
  return useContext(SaveContext);
}
