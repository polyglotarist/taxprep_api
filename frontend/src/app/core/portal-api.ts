import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Message, PortalDocument, PortalEngagement, PortalInvoice, PortalProfile } from './models';

const BASE = '/api/v1/portal';

/** The signed-in client's own data. The server scopes every call to the login. */
@Injectable({ providedIn: 'root' })
export class PortalApi {
  private readonly http = inject(HttpClient);

  me(): Observable<PortalProfile> {
    return this.http.get<PortalProfile>(`${BASE}/me`);
  }

  engagements(): Observable<PortalEngagement[]> {
    return this.http.get<PortalEngagement[]>(`${BASE}/engagements`);
  }

  sign(engagementId: number, fullName: string): Observable<PortalEngagement> {
    return this.http.post<PortalEngagement>(`${BASE}/engagements/${engagementId}/sign`, { fullName });
  }

  documents(engagementId: number): Observable<PortalDocument[]> {
    return this.http.get<PortalDocument[]>(`${BASE}/engagements/${engagementId}/documents`);
  }

  upload(documentId: number, file: File): Observable<PortalDocument> {
    const form = new FormData();
    form.append('file', file, file.name);
    return this.http.post<PortalDocument>(`${BASE}/documents/${documentId}/file`, form);
  }

  download(document: PortalDocument): void {
    this.http.get(`${BASE}/documents/${document.id}/file`, { responseType: 'blob' }).subscribe((blob) => {
      const url = URL.createObjectURL(blob);
      Object.assign(window.document.createElement('a'), { href: url, download: document.fileName ?? 'document' }).click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    });
  }

  invoices(): Observable<PortalInvoice[]> {
    return this.http.get<PortalInvoice[]>(`${BASE}/invoices`);
  }

  messages(engagementId: number): Observable<Message[]> {
    return this.http.get<Message[]>(`${BASE}/engagements/${engagementId}/messages`);
  }

  sendMessage(engagementId: number, body: string): Observable<Message> {
    return this.http.post<Message>(`${BASE}/engagements/${engagementId}/messages`, { body });
  }
}
