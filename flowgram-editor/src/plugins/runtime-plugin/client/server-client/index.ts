/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import {
  FlowGramAPIName,
  IRuntimeClient,
  TaskCancelDefine,
  TaskCancelInput,
  TaskCancelOutput,
  TaskReportDefine,
  TaskReportInput,
  TaskReportOutput,
  TaskResultDefine,
  TaskResultInput,
  TaskResultOutput,
  TaskRunDefine,
  TaskRunInput,
  TaskRunOutput,
  TaskValidateDefine,
  TaskValidateInput,
  TaskValidateOutput,
} from '@flowgram.ai/runtime-interface';
import { injectable } from '@flowgram.ai/free-layout-editor';

import { ServerConfig } from '../../type';
import type {
  ComponentDefinition,
  NodeRunInput,
  NodeRunOutput,
  ServerEnvelope,
  ServerError,
} from './type';
import { DEFAULT_SERVER_CONFIG } from './constant';

@injectable()
export class WorkflowRuntimeServerClient implements IRuntimeClient {
  private config: ServerConfig = DEFAULT_SERVER_CONFIG;

  constructor() {}

  public init(config: ServerConfig) {
    this.config = config;
  }

  public async [FlowGramAPIName.TaskRun](input: TaskRunInput): Promise<TaskRunOutput | undefined> {
    return this.request<TaskRunOutput>('/runtime/run', TaskRunDefine.method, {
      body: input,
      errorMessage: '任务运行接口调用失败',
    });
  }

  public async [FlowGramAPIName.TaskReport](
    input: TaskReportInput
  ): Promise<TaskReportOutput | undefined> {
    return this.request<TaskReportOutput>('/runtime/report', TaskReportDefine.method, {
      queryParams: { taskID: input.taskID },
      errorMessage: '任务报告接口调用失败',
    });
  }

  public async [FlowGramAPIName.TaskResult](
    input: TaskResultInput
  ): Promise<TaskResultOutput | undefined> {
    return this.request<TaskResultOutput>('/runtime/result', TaskResultDefine.method, {
      queryParams: { taskID: input.taskID },
      errorMessage: '任务结果接口调用失败',
    });
  }

  public async [FlowGramAPIName.TaskCancel](input: TaskCancelInput): Promise<TaskCancelOutput> {
    const result = await this.request<TaskCancelOutput>(
      '/runtime/cancel',
      TaskCancelDefine.method,
      {
        body: input,
        errorMessage: '取消任务接口调用失败',
        fallbackValue: { success: false },
      }
    );
    return result ?? { success: false };
  }

  public async [FlowGramAPIName.TaskValidate](
    input: TaskValidateInput
  ): Promise<TaskValidateOutput | undefined> {
    return this.request<TaskValidateOutput>('/runtime/validate', TaskValidateDefine.method, {
      body: input,
      errorMessage: '任务校验接口调用失败',
    });
  }

  public async NodeRun(input: NodeRunInput): Promise<NodeRunOutput | undefined> {
    return this.request<NodeRunOutput>('/runtime/node/run', 'POST', {
      body: input,
      errorMessage: '节点运行接口调用失败',
    });
  }

  public async ListComponents(input: {
    category?: string;
    bizType?: string;
  }): Promise<ComponentDefinition[] | undefined> {
    return this.request<ComponentDefinition[]>('/runtime/components', 'GET', {
      queryParams: {
        category: input.category,
        bizType: input.bizType,
      },
      errorMessage: '组件列表接口调用失败',
      fallbackValue: [],
    });
  }

  // Generic request method to reduce code duplication
  private async request<T>(
    path: string,
    method: string,
    options: {
      body?: unknown;
      queryParams?: Record<string, string | undefined>;
      errorMessage: string;
      fallbackValue?: T;
    }
  ): Promise<T | undefined> {
    try {
      const url = this.url(path, options.queryParams);
      const requestOptions: RequestInit = {
        method,
        redirect: 'follow',
      };

      if (options.body) {
        requestOptions.headers = {
          'Content-Type': 'application/json',
        };
        requestOptions.body = JSON.stringify(options.body);
      }

      const response = await fetch(url, requestOptions);
      const output: T | ServerEnvelope<T> | ServerError = await response.json();

      if (this.isEnvelope(output)) {
        if (!output.success) {
          console.error(options.errorMessage, output);
          return options.fallbackValue;
        }
        return output.data;
      }

      if (this.isError(output)) {
        console.error(options.errorMessage, output);
        return options.fallbackValue;
      }

      return output;
    } catch (error) {
      console.error(error);
      return options.fallbackValue;
    }
  }

  // Build URL with query parameters
  private url(path: string, queryParams?: Record<string, string | undefined>): string {
    const apiBasePath = this.config.apiBasePath || '/flowgram/api';
    const baseURL = this.getURL(`${this.normalizeBasePath(apiBasePath)}${path}`);
    if (!queryParams) {
      return baseURL;
    }

    const searchParams = new URLSearchParams();
    Object.entries(queryParams).forEach(([key, value]) => {
      if (value !== undefined) {
        searchParams.set(key, value);
      }
    });
    if (!searchParams.toString()) {
      return baseURL;
    }
    return `${baseURL}?${searchParams.toString()}`;
  }

  private normalizeBasePath(path: string): string {
    if (!path) {
      return '';
    }
    const withLeadingSlash = path.startsWith('/') ? path : `/${path}`;
    return withLeadingSlash.replace(/\/+$/, '');
  }

  private isError(output: unknown | undefined): output is ServerError {
    return !!output && (output as ServerError).code !== undefined;
  }

  private isEnvelope<T>(output: unknown | undefined): output is ServerEnvelope<T> {
    return !!output && typeof (output as ServerEnvelope<T>).success === 'boolean';
  }

  private getURL(path: string): string {
    const protocol = this.config.protocol ?? window.location.protocol;
    const host = this.config.port
      ? `${this.config.domain}:${this.config.port}`
      : this.config.domain;
    return `${protocol}://${host}${path}`;
  }
}
