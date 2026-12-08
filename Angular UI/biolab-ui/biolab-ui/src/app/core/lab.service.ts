import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { CONFIG } from './config';
import { Experiment, ExperimentSummary, LabResult, Observation, Page } from './models';

function unwrap<T>(r: T[] | Page<T>): T[] {
  return Array.isArray(r) ? r : (r.content ?? []);
}

/**
 * Lab Data Service (REST). The list and "create" only need the access token.
 * Everything under /experiments/{id}/... also needs the ticket in X-Ticket-Id.
 */
@Injectable({ providedIn: 'root' })
export class LabService {
  private http = inject(HttpClient);
  private base = `${CONFIG.apiBase}/lab`;

  private withTicket(ticketId: string) {
    return { headers: { 'X-Ticket-Id': ticketId } };
  }

  async listExperiments(): Promise<ExperimentSummary[]> {
    return unwrap(await firstValueFrom(
      this.http.get<ExperimentSummary[] | Page<ExperimentSummary>>(`${this.base}/experiments`)));
  }

  createExperiment(title: string, description: string): Promise<unknown> {
    return firstValueFrom(this.http.post(`${this.base}/experiments`, { title, description }));
  }

  experiment(id: string, ticketId: string): Promise<Experiment> {
    return firstValueFrom(this.http.get<Experiment>(
      `${this.base}/experiments/${encodeURIComponent(id)}`, this.withTicket(ticketId)));
  }

  async results(id: string, ticketId: string): Promise<LabResult[]> {
    return unwrap(await firstValueFrom(this.http.get<LabResult[] | Page<LabResult>>(
      `${this.base}/experiments/${encodeURIComponent(id)}/results`, this.withTicket(ticketId))));
  }

  async observations(id: string, ticketId: string): Promise<Observation[]> {
    return unwrap(await firstValueFrom(this.http.get<Observation[] | Page<Observation>>(
      `${this.base}/experiments/${encodeURIComponent(id)}/observations`, this.withTicket(ticketId))));
  }

  addResult(id: string, ticketId: string, body: { value: string; unit: string }): Promise<unknown> {
    return firstValueFrom(this.http.post(
      `${this.base}/experiments/${encodeURIComponent(id)}/results`, body, this.withTicket(ticketId)));
  }

  addObservation(id: string, ticketId: string, text: string): Promise<unknown> {
    return firstValueFrom(this.http.post(
      `${this.base}/experiments/${encodeURIComponent(id)}/observations`, { text }, this.withTicket(ticketId)));
  }

  exportData(id: string, ticketId: string): Promise<Blob> {
    return firstValueFrom(this.http.get(
      `${this.base}/experiments/${encodeURIComponent(id)}/export`,
      { headers: { 'X-Ticket-Id': ticketId }, responseType: 'blob' }));
  }
}
