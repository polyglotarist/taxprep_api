import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Engagement, EngagementStatus, Page } from './models';

export interface EngagementFilter {
  status?: EngagementStatus;
  clientId?: number;
  preparerId?: number;
  taxYear?: number;
}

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
    return this.http.get<Page<Engagement>>('/api/v1/engagements', { params });
  }
}
