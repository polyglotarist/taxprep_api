import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Engagement, ReviewQueueItem, ReviewRound } from './models';

@Injectable({ providedIn: 'root' })
export class ReviewApi {
  private readonly http = inject(HttpClient);

  queue(): Observable<ReviewQueueItem[]> {
    return this.http.get<ReviewQueueItem[]>('/api/v1/reviews/queue');
  }

  rounds(engagementId: number): Observable<ReviewRound[]> {
    return this.http.get<ReviewRound[]>(`/api/v1/engagements/${engagementId}/reviews`);
  }

  approve(engagementId: number, comments: string | null): Observable<Engagement> {
    return this.http.post<Engagement>(`/api/v1/engagements/${engagementId}/review/approve`, { comments });
  }

  sendBack(engagementId: number, comments: string): Observable<Engagement> {
    return this.http.post<Engagement>(`/api/v1/engagements/${engagementId}/review/send-back`, { comments });
  }
}
