/**
 * Copyright (c) 2025 Bytedance Ltd. and/or its affiliates
 * SPDX-License-Identifier: MIT
 */

import {
  IReport,
  NodeReport,
  WorkflowInputs,
  WorkflowOutputs,
  WorkflowStatus,
} from '@flowgram.ai/runtime-interface';
import {
  injectable,
  inject,
  WorkflowDocument,
  Playground,
  WorkflowLineEntity,
  WorkflowNodeEntity,
  Emitter,
} from '@flowgram.ai/free-layout-editor';

import { WorkflowRuntimeClient } from '../client';
import { GetGlobalVariableSchema } from '../../variable-panel-plugin';
import { WorkflowNodeType } from '../../../nodes';

const SYNC_TASK_REPORT_INTERVAL = 500;

const TERMINATED_WORKFLOW_STATUSES = new Set<string>([
  WorkflowStatus.Succeeded,
  WorkflowStatus.Failed,
  WorkflowStatus.Cancelled,
]);

const isWorkflowTerminated = (workflowStatus?: IReport['workflowStatus']): boolean => {
  if (!workflowStatus) {
    return false;
  }
  return (
    workflowStatus.terminated === true || TERMINATED_WORKFLOW_STATUSES.has(workflowStatus.status)
  );
};

const isWorkflowSucceeded = (workflowStatus?: IReport['workflowStatus']): boolean =>
  workflowStatus?.status === WorkflowStatus.Succeeded;

interface NodeRunningStatus {
  nodeID: string;
  status: WorkflowStatus;
  nodeResultLength: number;
}

@injectable()
export class WorkflowRuntimeService {
  @inject(Playground) playground: Playground;

  @inject(WorkflowDocument) document: WorkflowDocument;

  @inject(WorkflowRuntimeClient) runtimeClient: WorkflowRuntimeClient;

  @inject(GetGlobalVariableSchema) getGlobalVariableSchema: GetGlobalVariableSchema;

  private runningNodes: WorkflowNodeEntity[] = [];

  private taskID?: string;

  private syncTaskReportIntervalID?: ReturnType<typeof setInterval>;

  private syncingTaskReport = false;

  private reportEmitter = new Emitter<NodeReport>();

  private resetEmitter = new Emitter<{}>();

  private resultEmitter = new Emitter<{
    errors?: string[];
    result?: {
      inputs: WorkflowInputs;
      outputs: WorkflowOutputs;
    };
  }>();

  private nodeRunningStatus: Map<string, NodeRunningStatus>;

  public onNodeReportChange = this.reportEmitter.event;

  public onReset = this.resetEmitter.event;

  public onResultChanged = this.resultEmitter.event;

  public isFlowingLine(line: WorkflowLineEntity) {
    return this.runningNodes.some((node) => node.lines.inputLines.includes(line));
  }

  public async taskRun(inputs: WorkflowInputs): Promise<string | undefined> {
    if (this.taskID) {
      await this.taskCancel();
    }
    const isFormValid = await this.validateForm();
    if (!isFormValid) {
      this.resultEmitter.fire({
        errors: ['表单校验失败'],
      });
      return;
    }
    const schema = {
      ...this.document.toJSON(),
      globalVariable: this.getGlobalVariableSchema(),
    };

    const validateResult = await this.runtimeClient.TaskValidate({
      schema: JSON.stringify(schema),
      inputs,
    });
    if (!validateResult?.valid) {
      this.resultEmitter.fire({
        errors: validateResult?.errors ?? ['服务端内部错误'],
      });
      return;
    }
    this.reset();
    let taskID: string | undefined;
    try {
      const output = await this.runtimeClient.TaskRun({
        schema: JSON.stringify(schema),
        inputs,
      });
      taskID = output?.taskID;
    } catch (e) {
      this.resultEmitter.fire({
        errors: [(e as Error)?.message],
      });
      return;
    }
    if (!taskID) {
      this.resultEmitter.fire({
        errors: ['任务运行失败'],
      });
      return;
    }
    this.taskID = taskID;
    this.syncTaskReportIntervalID = setInterval(() => {
      void this.syncTaskReport();
    }, SYNC_TASK_REPORT_INTERVAL);
    void this.syncTaskReport();
    return this.taskID;
  }

  public async nodeRun(nodeID: string, inputs: WorkflowInputs): Promise<string | undefined> {
    if (this.taskID) {
      await this.taskCancel();
    }
    const node = this.document.getAllNodes().find((item) => item.id === nodeID);
    const isFormValid = await node?.form?.validate();
    if (isFormValid === false) {
      this.resultEmitter.fire({
        errors: ['表单校验失败'],
      });
      return;
    }
    const schema = {
      ...this.document.toJSON(),
      globalVariable: this.getGlobalVariableSchema(),
    };
    this.reset();
    let taskID: string | undefined;
    try {
      const output = await this.runtimeClient.NodeRun({
        schema: JSON.stringify(schema),
        nodeID,
        inputs,
      });
      taskID = output?.taskID;
    } catch (e) {
      this.resultEmitter.fire({
        errors: [(e as Error)?.message],
      });
      return;
    }
    if (!taskID) {
      this.resultEmitter.fire({
        errors: ['节点运行失败'],
      });
      return;
    }
    this.taskID = taskID;
    this.syncTaskReportIntervalID = setInterval(() => {
      void this.syncTaskReport();
    }, SYNC_TASK_REPORT_INTERVAL);
    void this.syncTaskReport();
    return this.taskID;
  }

  public async taskCancel(): Promise<void> {
    if (!this.taskID) {
      return;
    }
    const taskID = this.taskID;
    try {
      await this.runtimeClient.TaskCancel({
        taskID,
      });
    } finally {
      if (this.taskID === taskID) {
        this.stopTaskReportSync();
      }
    }
  }

  private async validateForm(): Promise<boolean> {
    const allForms = this.document.getAllNodes().map((node) => node.form);
    const formValidations = await Promise.all(allForms.map(async (form) => form?.validate()));
    const validations = formValidations.filter((validation) => validation !== undefined);
    const isValid = validations.every((validation) => validation);
    return isValid;
  }

  private reset(): void {
    this.taskID = undefined;
    this.nodeRunningStatus = new Map();
    this.runningNodes = [];
    if (this.syncTaskReportIntervalID) {
      clearInterval(this.syncTaskReportIntervalID);
      this.syncTaskReportIntervalID = undefined;
    }
    this.syncingTaskReport = false;
    this.resetEmitter.fire({});
  }

  private async syncTaskReport(): Promise<void> {
    if (!this.taskID || this.syncingTaskReport) {
      return;
    }
    const taskID = this.taskID;
    this.syncingTaskReport = true;
    let report: IReport | undefined;
    try {
      report = await this.runtimeClient.TaskReport({ taskID });
    } catch (error) {
      console.error('Sync task report failed', error);
    } finally {
      this.syncingTaskReport = false;
    }
    if (!this.taskID || this.taskID !== taskID) {
      return;
    }
    if (!report?.workflowStatus) {
      this.stopTaskReportSync();
      this.resultEmitter.fire({
        errors: ['同步运行报告失败'],
      });
      return;
    }
    const { workflowStatus, inputs = {}, outputs = {}, messages } = report;
    this.updateReport(report);
    if (isWorkflowTerminated(workflowStatus)) {
      this.stopTaskReportSync();
      if (isWorkflowSucceeded(workflowStatus) || Object.keys(outputs || {}).length > 0) {
        this.resultEmitter.fire({ result: { inputs, outputs } });
      } else {
        const errorMessages = messages?.error?.map((message) =>
          message.nodeID ? `${message.nodeID}: ${message.message}` : message.message
        );
        this.resultEmitter.fire({
          errors: errorMessages?.length ? errorMessages : ['任务运行失败'],
        });
      }
    }
  }

  private stopTaskReportSync(): void {
    if (this.syncTaskReportIntervalID) {
      clearInterval(this.syncTaskReportIntervalID);
      this.syncTaskReportIntervalID = undefined;
    }
    this.taskID = undefined;
    this.syncingTaskReport = false;
    this.runningNodes = [];
    this.document.linesManager.forceUpdate();
  }

  private updateReport(report: IReport): void {
    const { reports } = report;
    this.runningNodes = [];
    this.document
      .getAllNodes()
      .filter(
        (node) =>
          ![WorkflowNodeType.BlockStart, WorkflowNodeType.BlockEnd].includes(
            node.flowNodeType as WorkflowNodeType
          )
      )
      .forEach((node) => {
        const nodeID = node.id;
        const nodeReport = reports[nodeID];
        if (!nodeReport) {
          return;
        }
        if (nodeReport.status === WorkflowStatus.Processing) {
          this.runningNodes.push(node);
        }
        const runningStatus = this.nodeRunningStatus.get(nodeID);
        if (
          !runningStatus ||
          nodeReport.status !== runningStatus.status ||
          nodeReport.snapshots.length !== runningStatus.nodeResultLength
        ) {
          this.nodeRunningStatus.set(nodeID, {
            nodeID,
            status: nodeReport.status,
            nodeResultLength: nodeReport.snapshots.length,
          });
          this.reportEmitter.fire(nodeReport);
          this.document.linesManager.forceUpdate();
        } else if (nodeReport.status === WorkflowStatus.Processing) {
          this.reportEmitter.fire(nodeReport);
        }
      });
  }
}
