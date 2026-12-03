import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { InboxItem, Message } from './models';

@Injectable({ providedIn: 'root' })
export class MessageApi {
  private readonly http = inject(HttpClient);

  inbox(): Observable<InboxItem[]> {
    return this.http.get<InboxItem[]>('/api/v1/messages/inbox');
  }

  /** Opening the thread marks the client's messages as read. */
  thread(engagementId: number): Observable<Message[]> {
    return this.http.get<Message[]>(`/api/v1/engagements/${engagementId}/messages`);
  }

  send(engagementId: number, body: string): Observable<Message> {
    return this.http.post<Message>(`/api/v1/engagements/${engagementId}/messages`, { body });
  }
}
