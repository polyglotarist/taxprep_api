import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Engagement, EngagementStatus, Page, StatusChange } from './models';

export interface EngagementFilter {
  status?: EngagementStatus;
  clientId?: number;
  preparerId?: number;
  taxYear?: number;
}

export interface NewEngagement {
  clientId: number;
  serviceId: number;
  taxYear: number;
  preparerId: number | null;
  notes: string | null;
  extendsEngagementId?: number | null;
}

const BASE = '/api/v1/engagements';

@Injectable({ providedIn: 'root' })
export class EngagementApi {
  private readonly http = inject(HttpClient);

  /** Up to 500 engagements, enough for a small firm's board. */
  list(filter: EngagementFilter = {}): Observable<Page<Engagement>> {
    let params = new HttpParams().set('size', 500).set('sort', 'dueDate,asc');
    for (const [key, value] of Object.entries(filter)) {
      if (value !== undefined && value !== null) {
        params = params.set(key, value);
      }
    }
    return this.http.get<Page<Engagement>>(BASE, { params });
  }

  get(id: number): Observable<Engagement> {
    return this.http.get<Engagement>(`${BASE}/${id}`);
  }

  create(body: NewEngagement): Observable<Engagement> {
    return this.http.post<Engagement>(BASE, body);
  }

  changeStatus(id: number, status: EngagementStatus, note: string | null): Observable<Engagement> {
    return this.http.patch<Engagement>(`${BASE}/${id}/status`, { status, note });
  }

  /** Positive = refund, negative = tax owed. */
  setResult(id: number, amount: number): Observable<Engagement> {
    return this.http.patch<Engagement>(`${BASE}/${id}/result`, { amount });
  }

  paperSignature(id: number): Observable<Engagement> {
    return this.http.post<Engagement>(`${BASE}/${id}/paper-signature`, {});
  }

  assignPreparer(id: number, preparerId: number): Observable<Engagement> {
    return this.http.patch<Engagement>(`${BASE}/${id}/preparer`, { preparerId });
  }

  setExtension(id: number, extensionFiled: boolean): Observable<Engagement> {
    return this.http.patch<Engagement>(`${BASE}/${id}/extension`, { extensionFiled });
  }

  history(id: number): Observable<StatusChange[]> {
    return this.http.get<StatusChange[]>(`${BASE}/${id}/history`);
  }
}
