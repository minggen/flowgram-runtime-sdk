/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import { ObjectSourceInput } from './object-source-input';

export function Headers() {
  return (
    <ObjectSourceInput label="headers" sourceName="headersSource" valuesName="headersValues" />
  );
}
